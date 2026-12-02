#!/usr/bin/env bash
# Mostra as assinaturas de uma classe do Minecraft (nomes Mojang) numa versão:
#   ./scripts/mcp.sh 1.21.3 net.minecraft.world.entity.Entity [regex]
set -uo pipefail
cd "$(dirname "$0")/.."
v="$1"; cls="$2"; pat="${3:-.}"
jars=$(find .gradle/loom-cache versions/"$v"/.gradle "$HOME/.gradle/caches/fabric-loom" -path "*minecraft*" -name "*.jar" 2>/dev/null \
  | grep -F -- "$v" | grep -vE "sources|libraries|natives" | sort -u)
for j in $jars; do
  if unzip -l "$j" "$(echo "$cls" | tr . /).class" >/dev/null 2>&1; then
    javap -p -cp "$j" "$cls" | grep -E -- "$pat"
    exit 0
  fi
done
echo "classe não encontrada para $v; jars:"; echo "$jars" | head
