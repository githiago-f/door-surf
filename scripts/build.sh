#!/usr/bin/env bash
# Compila o mod. O .jar para publicar fica em build/libs/doorsurf-<versão>.jar
set -euo pipefail
cd "$(dirname "$0")/.."

java_major() { "$1" -version 2>&1 | sed -nE 's/.*version "([0-9]+).*/\1/p' | head -1; }
if [[ -z "${JAVA_HOME:-}" ]]; then
    for candidate in /usr/lib/jvm/java-{25,26,27,28}-openjdk /usr/lib/jvm/default; do
        if [[ -x "$candidate/bin/java" ]] && (( $(java_major "$candidate/bin/java") >= 25 )); then
            export JAVA_HOME="$candidate"
            break
        fi
    done
fi

chmod +x ./gradlew
./gradlew build "$@"
echo
ls -1 build/libs/*.jar | grep -v -- '-sources' || true
