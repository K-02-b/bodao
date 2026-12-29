#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
umask 077
B=sdk/android-15
A=sdk/android-37.0/android.jar
mkdir -p build
D="$(mktemp -d build/runner.XXXXXX)"
mkdir -p "$D"/{classes,dex}
APP="$(ls -t build/apk.*/app.jar | head -1)"
manifest=android/tests/AndroidManifest.xml
output=build/QA.apk
if [[ ${PREVIEW:-no} == yes ]]; then
    manifest="$D/AndroidManifest.xml"
    sed 's/package="app.bodao.mobile.tests"/package="app.bodao.mobile.preview.tests"/;s/targetPackage="app.bodao.mobile"/targetPackage="app.bodao.mobile.preview"/' android/tests/AndroidManifest.xml > "$manifest"
    output=build/QA-Preview.apk
fi
"$B/aapt2" link -I "$A" --manifest "$manifest" \
    --min-sdk-version 26 --target-sdk-version 37 --version-code 1 --version-name 0.1.0 -o "$D/base.apk"
java -jar sdk/ecj-3.39.0.jar -1.8 -encoding UTF-8 -proc:none -nowarn \
    -bootclasspath "$A:$B/core-lambda-stubs.jar" -classpath "$APP" \
    -d "$D/classes" android/tests/DeviceSmoke.java
(cd "$D/classes" && zip -qr ../test.jar .)
"$B/d8" --min-api 26 --lib "$A" --classpath "$APP" --output "$D/dex" "$D/test.jar"
(cd "$D/dex" && zip -q ../base.apk classes*.dex)
"$B/zipalign" -f -p 4 "$D/base.apk" "$D/aligned.apk"
export BODAO_STORE_PASS="$(cat sdk/test.pass)"
"$B/apksigner" sign --ks sdk/test.p12 --ks-pass env:BODAO_STORE_PASS --v4-signing-enabled false \
    --out "$output" "$D/aligned.apk"
unset BODAO_STORE_PASS
"$B/apksigner" verify "$output"
echo 'Build complete. Use a fresh offline AVD for QA. See README.md.'
