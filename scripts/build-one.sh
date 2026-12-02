#!/usr/bin/env bash
# Compila uma versão: ./scripts/build-one.sh 1.21.1   (log em build/logs/<versão>.log)
set -uo pipefail
cd "$(dirname "$0")/.."
v="${1:?versão}"
mkdir -p build/logs
./gradlew ":$v:build" --console=plain > "build/logs/$v.log" 2>&1
code=$?
grep -E "error:|warning: \[removal\]|BUILD|FAILURE|What went wrong|^> " "build/logs/$v.log" | head -60
echo "EXIT=$code"
exit $code
