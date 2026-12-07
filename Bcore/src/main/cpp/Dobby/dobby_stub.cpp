// Stub Dobby untuk ABI tanpa prebuilt libdobby.a (x86_64 / emulator).
// Hook inline (spoof system property) tidak aktif di ABI ini; fitur lain tetap jalan.
#include "dobby.h"

extern "C" int DobbyHook(void *, void *, void **) { return -1; }
