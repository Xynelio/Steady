#!/usr/bin/env bash
# Download build tools only; review Android SDK terms before running.
set -euo pipefail
cache=${STEADY_TOOLS:-$HOME/.cache/steady}
mkdir -p "$cache"
cd "$cache"
fetch() {
    local name=${1##*/}
    if [[ ! -f "$name" ]]; then
        curl --fail --location --proto '=https' --retry 2 -o "$name.part" "$1"
        mv "$name.part" "$name"
    fi
    echo "$2  $name" | sha256sum --check -
    if [[ $name == *.zip ]]; then unzip -qo "$name"; fi
}
fetch https://dl.google.com/android/repository/platform-35_r02.zip 0988cacad01b38a18a47bac14a0695f246bc76c1b06c0eeb8eb0dc825ab0c8e0
fetch https://dl.google.com/android/repository/build-tools_r35_linux.zip bd3a4966912eb8b30ed0d00b0cda6b6543b949d5ffe00bea54c04c81e1561d88
fetch https://github.com/JetBrains/kotlin/releases/download/v2.2.21/kotlin-compiler-2.2.21.zip a623871f1cd9c938946948b70ef9170879f0758043885bbd30c32f024e511714
fetch https://dl.google.com/dl/android/maven2/com/android/tools/r8/8.11.18/r8-8.11.18.jar fbe6f7d59d46d6296919f6cc4793536439921d357c9a6bbf45ea4acc3c8736a7
