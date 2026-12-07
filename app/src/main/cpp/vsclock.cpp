// Jam virtual untuk app di dalam Virtual Space.
// Menggeser CLOCK_REALTIME (dan turunannya) sebesar offset milidetik di proses app virtual.
// Jam monotonic/boottime tidak diubah supaya timer, animasi, dan jaringan tetap normal.
#include <jni.h>
#include <time.h>
#include <sys/time.h>
#include <atomic>
#include <android/log.h>
#include "bytehook.h"

#define TAG "VsClock"

static std::atomic<long long> g_offset_ms{0};
static bool g_hooked = false;

static inline bool is_realtime(clockid_t id) {
    return id == CLOCK_REALTIME || id == CLOCK_REALTIME_COARSE
#ifdef CLOCK_TAI
        || id == CLOCK_TAI
#endif
        ;
}

static void shift_timespec(struct timespec *ts, long long ms) {
    long long ns = (long long)ts->tv_nsec + (ms % 1000) * 1000000LL;
    long long sec = (long long)ts->tv_sec + ms / 1000;
    if (ns >= 1000000000LL) { ns -= 1000000000LL; sec++; }
    else if (ns < 0) { ns += 1000000000LL; sec--; }
    ts->tv_sec = (time_t)sec;
    ts->tv_nsec = (long)ns;
}


static int proxy_clock_gettime(clockid_t id, struct timespec *ts) {
    BYTEHOOK_STACK_SCOPE();
    int r = BYTEHOOK_CALL_PREV(proxy_clock_gettime, id, ts);
    long long off = g_offset_ms.load(std::memory_order_relaxed);
    if (r == 0 && ts != nullptr && off != 0 && is_realtime(id)) shift_timespec(ts, off);
    return r;
}

static int proxy_gettimeofday(struct timeval *tv, void *tz) {
    BYTEHOOK_STACK_SCOPE();
    int r = BYTEHOOK_CALL_PREV(proxy_gettimeofday, tv, tz);
    long long off = g_offset_ms.load(std::memory_order_relaxed);
    if (r == 0 && tv != nullptr && off != 0) {
        long long us = (long long)tv->tv_sec * 1000000LL + tv->tv_usec + off * 1000LL;
        tv->tv_sec = (time_t)(us / 1000000LL);
        tv->tv_usec = (suseconds_t)(us % 1000000LL);
        if (tv->tv_usec < 0) { tv->tv_usec += 1000000; tv->tv_sec--; }
    }
    return r;
}

static time_t proxy_time(time_t *out) {
    BYTEHOOK_STACK_SCOPE();
    time_t t = BYTEHOOK_CALL_PREV(proxy_time, nullptr);
    long long off = g_offset_ms.load(std::memory_order_relaxed);
    if (t != (time_t)-1) t = (time_t)(t + off / 1000);
    if (out != nullptr) *out = t;
    return t;
}

static bool install_hooks() {
    if (g_hooked) return true;
    if (bytehook_init(BYTEHOOK_MODE_AUTOMATIC, false) != 0) {
        __android_log_print(ANDROID_LOG_WARN, TAG, "bytehook_init gagal");
        return false;
    }
    // hook_all juga berlaku untuk library yang dimuat belakangan (library native app virtual)
    bytehook_hook_all(nullptr, "clock_gettime", (void *)proxy_clock_gettime, nullptr, nullptr);
    bytehook_hook_all(nullptr, "gettimeofday", (void *)proxy_gettimeofday, nullptr, nullptr);
    bytehook_hook_all(nullptr, "time", (void *)proxy_time, nullptr, nullptr);
    g_hooked = true;
    return true;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_aisuma_virtualspace_space_VsNative_setClockOffset(JNIEnv *, jclass, jlong offsetMs) {
    g_offset_ms.store((long long)offsetMs);
    if (offsetMs == 0) return JNI_TRUE; // tidak perlu memasang hook
    bool ok = install_hooks();
    __android_log_print(ANDROID_LOG_INFO, TAG, "offset=%lld ms hook=%d", (long long)offsetMs, ok);
    return ok ? JNI_TRUE : JNI_FALSE;
}
