#!/usr/bin/env bash
# Abre o Minecraft de desenvolvimento com o Door Surf carregado.
#   ./scripts/run-client.sh            -> 1.21.1
#   ./scripts/run-client.sh 26.3       -> qualquer versão listada em settings.gradle.kts
# O mundo de teste e as opções ficam em ./run (compartilhado entre versões; ignorado pelo Git).
set -euo pipefail
cd "$(dirname "$0")/.."
version="${1:-1.21.1}"
shift || true

# O Fabric Loom 1.19 precisa de Java 25+ para rodar o Gradle.
# O jogo roda com o JDK certo de cada versão (21 ou 25), baixado automaticamente pelo Gradle.
java_major() { "$1" -version 2>&1 | sed -nE 's/.*version "([0-9]+).*/\1/p' | head -1; }

if [[ -z "${JAVA_HOME:-}" ]]; then
    for candidate in /usr/lib/jvm/java-{25,26,27,28}-openjdk /usr/lib/jvm/default; do
        if [[ -x "$candidate/bin/java" ]] && (( $(java_major "$candidate/bin/java") >= 25 )); then
            export JAVA_HOME="$candidate"
            break
        fi
    done
fi

JAVA_BIN="${JAVA_HOME:+$JAVA_HOME/bin/}java"
if ! command -v "$JAVA_BIN" >/dev/null || (( $(java_major "$JAVA_BIN") < 25 )); then
    echo "Erro: é preciso Java 25 ou mais novo (ex.: sudo pacman -S jdk-openjdk)." >&2
    exit 1
fi

chmod +x ./gradlew
exec ./gradlew ":$version:runClient" "$@"
