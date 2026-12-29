#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
umask 077
mkdir -p build release
B=sdk/android-15
A=sdk/android-37.0/android.jar
D="$(mktemp -d build/apk.XXXXXX)"
manifest=android/AndroidManifest.xml
output=Bodao-Android.apk
extra=()
if [[ ${PREVIEW:-no} == yes ]]; then
    manifest="$D/AndroidManifest.xml"
    sed 's/android:label="泊岛"/android:label="泊岛试用"/' android/AndroidManifest.xml > "$manifest"
    extra=(--rename-manifest-package app.bodao.mobile.preview)
    output=Bodao-Preview.apk
fi
mkdir -p "$D"/{classes,gen,dex,assets}
mkdir -p "$D/assets/media"
cp public/media/*.jpg "$D/assets/media/"
node tools/seed.mjs "$D/assets/demo.json"
if [ -f public/NOTICE.txt ]; then cp public/NOTICE.txt "$D/assets/NOTICE.txt"; fi
"$B/aapt2" compile --dir android/res -o "$D/res.zip"
"$B/aapt2" link -I "$A" --manifest "$manifest" "${extra[@]}" \
    --min-sdk-version 26 --target-sdk-version 37 --version-code 1 --version-name 0.1.0 \
    -A "$D/assets" --java "$D/gen" -o "$D/base.apk" "$D/res.zip"
mapfile -t sources < <(find android/src "$D/gen" -name '*.java' | sort)
java -jar sdk/ecj-3.39.0.jar -1.8 -encoding UTF-8 -proc:none -nowarn \
    -bootclasspath "$A:$B/core-lambda-stubs.jar" -classpath "sdk/jsoup-1.20.1.jar:sdk/core-3.5.3.jar" \
    -d "$D/classes" "${sources[@]}"
(cd "$D/classes" && zip -qr ../app.jar .)
"$B/d8" --min-api 26 --lib "$A" --output "$D/dex" \
    "$D/app.jar" sdk/jsoup-1.20.1.jar sdk/core-3.5.3.jar
(cd "$D/dex" && zip -q ../base.apk classes*.dex)
"$B/zipalign" -f -p 4 "$D/base.apk" "$D/aligned.apk"
# Local test signature only. Neither the test key nor its password is distributed.
if [ ! -f sdk/test.p12 ]; then
    openssl rand -hex 32 > sdk/test.pass
    export BODAO_STORE_PASS="$(cat sdk/test.pass)"
    keytool -genkeypair -keystore sdk/test.p12 -storetype PKCS12 -storepass:env BODAO_STORE_PASS \
        -alias bodao -dname 'CN=K-02-b' -keyalg RSA -keysize 3072 -validity 3650
fi
export BODAO_STORE_PASS="$(cat sdk/test.pass)"
"$B/apksigner" sign --ks sdk/test.p12 --ks-pass env:BODAO_STORE_PASS --v4-signing-enabled false \
    --out "$D/Bodao-Android.apk" "$D/aligned.apk"
unset BODAO_STORE_PASS
"$B/apksigner" verify --verbose "$D/Bodao-Android.apk"
"$B/zipalign" -c 4 "$D/Bodao-Android.apk"
cp "$D/Bodao-Android.apk" "release/$output"
sha256sum "release/$output"
