#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
P=android/src/app/bodao/mobile
mkdir -p build/native-tests
deps="sdk/json-20240303.jar:sdk/jsoup-1.20.1.jar:sdk/core-3.5.3.jar"
java -jar sdk/ecj-3.39.0.jar -1.8 -proc:none -encoding UTF-8 -classpath "$deps" \
    -d build/native-tests "$P/Watch.java" "$P/IslandData.java" "$P/ReadingTrail.java" android/tests/DomainTest.java
java -cp "build/native-tests:$deps" app.bodao.mobile.DomainTest
