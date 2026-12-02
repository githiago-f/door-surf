#!/usr/bin/env bash
# Abre o Minecraft de cada versão até carregar o menu e fecha, verificando se o mod
# (e os mixins) carregam sem erro. Uso: ./scripts/smoke-test.sh [versões...]
# Resultado em build/logs/smoke-<versão>.log e um resumo no final.
set -uo pipefail
cd "$(dirname "$0")/.."
mkdir -p build/logs
versions=("$@")
if [[ ${#versions[@]} -eq 0 ]]; then
    versions=(1.21.1 1.21.3 1.21.4 1.21.5 1.21.8 1.21.10 1.21.11 26.1.2 26.2 26.3)
fi

errors="Mixin apply.*failed|InvalidInjectionException|InvalidMixinException|Critical injection failure|Minecraft Crash Report|Exception in thread \"Render thread\""
declare -A result
for v in "${versions[@]}"; do
    log="build/logs/smoke-$v.log"
    ./gradlew ":$v:runClient" --console=plain > "$log" 2>&1 &
    pid=$!
    status="TIMEOUT"
    for _ in $(seq 1 120); do   # até 10 minutos (inclui download de assets)
        sleep 5
        if grep -qE -- "Sound engine started|Created: .*atlas" "$log" && grep -qE -- "Reloading ResourceManager" "$log"; then
            sleep 10   # deixa terminar de carregar os renderizadores
            if grep -qiE -- "$errors" "$log"; then
                status="ERRO"
            else
                status="OK"
            fi
            break
        fi
        if ! kill -0 $pid 2>/dev/null; then status="ERRO (fechou)"; break; fi
        if grep -qiE -- "$errors" "$log"; then status="ERRO"; break; fi
        if grep -qE -- "downloadAssets FAILED" "$log"; then status="ERRO (download de assets)"; break; fi
    done
    pkill -f "net.fabricmc.devlaunchinjector.Main" 2>/dev/null
    pkill -f "fabric.dli.env" 2>/dev/null
    kill $pid 2>/dev/null; wait $pid 2>/dev/null
    result[$v]=$status
    echo "$v: $status"
done

echo "===== resumo"
for v in "${versions[@]}"; do echo "$v: ${result[$v]}"; done
