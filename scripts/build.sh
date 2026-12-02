#!/usr/bin/env bash
# Compila o mod para TODAS as versões do Minecraft.
# Os jars ficam em build/libs/<versão do mod>/doorsurf-<versão>+<minecraft>.jar
#   ./scripts/build.sh            -> todas as versões
#   ./scripts/build.sh 1.21.1     -> só uma versão
set -uo pipefail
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
mkdir -p build/logs
if [[ $# -gt 0 ]]; then
    tasks=(); for v in "$@"; do tasks+=(":$v:buildAndCollect"); done
else
    tasks=(buildAndCollect)
fi

./gradlew "${tasks[@]}" --console=plain > build/logs/build.log 2>&1
code=$?
grep -E "error:|FAILED|What went wrong|BUILD (SUCCESSFUL|FAILED)" build/logs/build.log | head -30
echo
ls -1 build/libs/*/doorsurf-*.jar 2>/dev/null
exit $code
