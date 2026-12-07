#!/usr/bin/env bash
# Pakai: ./build.sh debug-arm | debug-emu | debug | apk | aab | keystore
# apk = APK release untuk sideload (arm64-v8a + x86_64). App ini targetSdk 28 (engine virtualisasi),
#       jadi tidak bisa diterima Play Store; AAB hanya untuk pemeriksaan.
set -euo pipefail
cd "$(dirname "$0")"
NAME="VirtualSpace"
SLUG="virtualspace"
KS="${APK_KEYSTORE_PATH:-$HOME/.android-keys/$SLUG-release.keystore}"
[ -x "$HOME/jdk21/bin/jlink" ] && export JAVA_HOME="$HOME/jdk21"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/android-sdk}"
mkdir -p dist

load_pass() {
  [ -n "${APK_KEYSTORE_PASS:-}" ] || source "$HOME/.android-keys/apk-default.env"
  export APK_KEYSTORE_PASS APK_KEYSTORE_PATH="$KS" APK_KEY_ALIAS="${APK_KEY_ALIAS:-$SLUG}"
}
debug_apk() { # abi
  ./gradlew :app:assembleDebug -PdebugAbi="$1" -q
  cp app/build/outputs/apk/debug/app-debug.apk "dist/$NAME-debug-$1.apk"
  echo "dist/$NAME-debug-$1.apk"
}

case "${1:-}" in
  debug-arm) debug_apk arm64-v8a ;;   # HP / pre-release
  debug-emu) debug_apk x86_64 ;;      # emulator
  debug)     debug_apk arm64-v8a; debug_apk x86_64 ;;
  keystore)
    load_pass
    [ -e "$KS" ] && { echo "keystore sudah ada, tidak ditimpa: $KS"; exit 0; }
    mkdir -p "$(dirname "$KS")"
    keytool -genkeypair -keystore "$KS" -alias "$APK_KEY_ALIAS" -keyalg RSA -keysize 4096 -validity 10000 \
      -dname "CN=Aisuma, C=ID" -storepass:env APK_KEYSTORE_PASS -keypass:env APK_KEYSTORE_PASS
    chmod 600 "$KS"; echo "dibuat: $KS (backup file ini)" ;;
  apk)
    load_pass
    [ -f "$KS" ] || { echo "keystore belum ada, jalankan: ./build.sh keystore" >&2; exit 1; }
    ./gradlew :app:assembleRelease -q ${ALLOW_TEST_ADS:+-PallowTestAds=true}
    cp app/build/outputs/apk/release/app-release.apk "dist/$NAME-release.apk"
    cp app/build/outputs/mapping/release/mapping.txt "dist/$NAME-mapping.txt"
    echo "dist/$NAME-release.apk" ;;
  aab)
    load_pass
    [ -f "$KS" ] || { echo "keystore belum ada, jalankan: ./build.sh keystore" >&2; exit 1; }
    ./gradlew :app:bundleRelease -q ${ALLOW_TEST_ADS:+-PallowTestAds=true}
    cp app/build/outputs/bundle/release/app-release.aab "dist/$NAME-release.aab"
    cp app/build/outputs/mapping/release/mapping.txt "dist/$NAME-mapping.txt"
    echo "dist/$NAME-release.aab" ;;
  *) echo "pakai: $0 debug-arm|debug-emu|debug|apk|aab|keystore" >&2; exit 2 ;;
esac
