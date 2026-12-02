#!/usr/bin/env bash
# Compila várias versões e mostra só os erros: ./scripts/build-many.sh 1.21.4 1.21.5
cd "$(dirname "$0")/.."
for v in "$@"; do
  echo "===== $v"
  ./scripts/build-one.sh "$v" | grep -E "error:|EXIT=|What went wrong" -A1 | grep -v "^--$" | head -40
done
