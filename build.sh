#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
cache=${STEADY_TOOLS:-$HOME/.cache/steady}
k="$cache/kotlinc"
b="$cache/android-15"
platform="$cache/android-35/android.jar"
out=build/public
mkdir -p "$out"
rm -f "$out"/{tests.jar,classes.jar,classes.dex,resources.zip,base.apk,Steady-unsigned.apk}
"$k/bin/kotlinc" -jvm-target 17 src/Rules.kt test/*.kt -d "$out/tests.jar"
java -cp "$out/tests.jar:$k/lib/kotlin-stdlib.jar" io.github.xynelio.steady.RulesTestKt
"$k/bin/kotlinc" -jvm-target 17 -classpath "$platform" src/*.kt -d "$out/classes.jar"
"$b/aapt2" compile --dir res -o "$out/resources.zip"
"$b/aapt2" link -I "$platform" -A assets --manifest AndroidManifest.xml -o "$out/base.apk" "$out/resources.zip"
java -cp "$cache/r8-8.11.18.jar" com.android.tools.r8.D8 --min-api 30 --lib "$platform" --output "$out" "$out/classes.jar" "$k/lib/kotlin-stdlib.jar"
(cd "$out" && TZ=UTC touch -t 200001010000 classes.dex && TZ=UTC zip -Xq base.apk classes.dex)
"$b/zipalign" -f 4 "$out/base.apk" "$out/Steady-unsigned.apk"
"$b/zipalign" -c 4 "$out/Steady-unsigned.apk"
"$b/aapt2" dump badging "$out/Steady-unsigned.apk" | grep -E '^(package:|launchable-activity:|targetSdkVersion:|sdkVersion:|uses-permission:)'
