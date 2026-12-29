#!/usr/bin/env bash
# Only use this on an empty Android Emulator. No X Island account is needed.
set -euo pipefail
cd "$(dirname "$0")/.."
serial="${ANDROID_SERIAL:?Select a clean AVD with ANDROID_SERIAL}"
[[ "$serial" =~ ^emulator-[0-9]+$ ]] || { echo "A local emulator is required."; exit 1; }
hardware="$(adb shell getprop ro.hardware | tr -d '\r')"
case "$hardware" in ranchu*|goldfish*) ;; *) echo "Not an AVD"; exit 1 ;; esac
api="$(adb shell getprop ro.build.version.sdk | tr -d '\r')"
[[ "$api" =~ ^[0-9]+$ && "$api" -ge 29 ]] || { echo "Choose Android 10 or newer."; exit 1; }

modes=(default)
if (( api >= 33 )); then
    case "${NOTIFICATIONS:-default}" in
        both) modes=(grant deny) ;;
        grant|deny|default) modes=("${NOTIFICATIONS:-default}") ;;
        *) echo "Use NOTIFICATIONS=both, grant, deny or default."; exit 1 ;;
    esac
fi
# Reuse an installation only after checking the installed APK byte for byte.
ensure_apk() {
    local pkg="$1" file="$2" expected actual
    expected="$(sha256sum "$file" | cut -d' ' -f1)"
    actual="$(adb shell "base=\$(pm path $pkg 2>/dev/null | grep '/base.apk$' | head -n 1 | cut -c9-); if [ -n \"\$base\" ]; then sha256sum \"\$base\"; fi" 2>/dev/null | cut -d ' ' -f1 | tr -d '\r')" || actual=""
    if [[ "$expected" == "$actual" ]]; then
        echo "Matching APK already installed for $pkg"
    else
        adb install --no-streaming -r "$file"
    fi
}
echo "Android API $api"
pkg=app.bodao.mobile
apk=release/Bodao-Android.apk
qa=build/QA.apk
results=build/results
if [[ ${PREVIEW:-no} == yes ]]; then
    pkg+=.preview
    apk=release/Bodao-Preview.apk
    qa=build/QA-Preview.apk
    results=build/preview-results
fi
fingerprint="$(sha256sum "$apk")"
ensure_apk "$pkg" "$apk"
ensure_apk "$pkg.tests" "$qa"
for mode in "${modes[@]}"; do
    dest="$results/api-$api"
    if [[ "$mode" == deny ]]; then dest+="-denied"; fi
    mkdir -p "$dest"
    echo "$fingerprint" | tee "$dest/under-test.sha256"
    case "$mode" in
        grant) adb shell pm grant "$pkg" android.permission.POST_NOTIFICATIONS ;;
        deny) adb shell pm revoke "$pkg" android.permission.POST_NOTIFICATIONS ;;
    esac
    adb shell am instrument -w -e gallery "${GALLERY:-no}" -e recreate "${RECREATE:-no}" "$pkg.tests/app.bodao.mobile.DeviceSmoke" | tee "$dest/results.tmp"
    grep -q 'INSTRUMENTATION_RESULT: result=PASS ' "$dest/results.tmp"
    if [[ "${RECREATE:-no}" == yes ]]; then
        grep -q "lifecycle=new activity and open database" "$dest/results.tmp"
    fi
    case "$mode" in
        grant) grep -q "pass=both native notifications present" "$dest/results.tmp" ;;
        deny) grep -q "pass=no notification before permission" "$dest/results.tmp" ;;
    esac
    sha256sum -c "$dest/under-test.sha256"
    adb shell 'wm size;wm density' | tr -d '\r' > "$dest/display.txt"
    mv "$dest/results.tmp" "$dest/results.log"
    mv "$dest/under-test.sha256" "$dest/apk.sha256"
    if [[ "${GALLERY:-no}" == yes ]]; then
        mkdir -p "$dest/screens"
        adb pull "/sdcard/Android/data/$pkg/files/screenshots/." "$dest/screens/"
    fi
done
