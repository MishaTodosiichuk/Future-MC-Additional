#!/usr/bin/env bash
# Димова перевірка: збирає мод, запускає dev-сервер (run-server/) без вікна, чекає на «Done» і шукає в лозі
# помилки, що стосуються futuremc_additional (рецепти, досягнення, звуки, винятки). Код виходу 0 — усе гаразд.
#
#   tools/smoke_test.sh            — з мережею (CI)
#   tools/smoke_test.sh --offline  — локально, з кешу Gradle
set -u
cd "$(dirname "$0")/.."

GRADLE_ARGS=("$@")   # далі ${X[@]+...}: у bash 3.2 (macOS) порожній масив з set -u — помилка
TIMEOUT=${SMOKE_TIMEOUT:-600}   # секунд на запуск сервера
LOG=run-server/logs/latest.log
MODID=futuremc_additional

echo "== збірка"
./gradlew ${GRADLE_ARGS[@]+"${GRADLE_ARGS[@]}"} build copyDevMods || exit 1

mkdir -p run-server
echo "eula=true" > run-server/eula.txt
# пласкі світи генеруються швидко; онлайн-режим не потрібен
if [ ! -f run-server/server.properties ]; then
    printf 'online-mode=false\nlevel-type=FLAT\nspawn-protection=0\n' > run-server/server.properties
fi
rm -f "$LOG"

echo "== запуск сервера (до ${TIMEOUT} с)"
# ресурси клієнта (звуки, мови) серверу не потрібні, а їх завантаження на чистій машині часом зривається
./gradlew --no-daemon ${GRADLE_ARGS[@]+"${GRADLE_ARGS[@]}"} runServer -x downloadAssets > run-server/smoke-gradle.log 2>&1 &
GRADLE_PID=$!

descendants() { # усі нащадки процесу $1
    local c
    for c in $(pgrep -P "$1" 2>/dev/null); do
        echo "$c"
        descendants "$c"
    done
}

stop_server() {
    # лише процеси, які запустив цей скрипт: gradlew (--no-daemon) і всі його нащадки, зокрема java сервера
    local pids
    pids="$(descendants "$GRADLE_PID") $GRADLE_PID"
    kill -TERM $pids 2>/dev/null
    sleep 5
    kill -KILL $pids 2>/dev/null
}
trap stop_server EXIT

started=0
for _ in $(seq 1 "$TIMEOUT"); do
    if [ -f "$LOG" ] && grep -q 'Done (' "$LOG"; then
        started=1
        break
    fi
    if ! kill -0 "$GRADLE_PID" 2>/dev/null; then
        break
    fi
    sleep 1
done

status=0
if [ "$started" -ne 1 ]; then
    echo "!! сервер не запустився (див. run-server/smoke-gradle.log і $LOG)"
    status=1
fi

if [ -f "$LOG" ]; then
    # помилки, що згадують мод: невдалі рецепти/досягнення, винятки з нашого пакета, проблеми з реєстрацією
    PATTERN='Parsing error|Couldn.t load|Exception|Missing|Duplicate|Caught|ERROR'
    hits=$( { grep -E "$PATTERN" "$LOG" | grep -iE "$MODID|com\.futuremcadditional"; \
              grep -E "^[[:space:]]+at com\.futuremcadditional\." "$LOG"; } | sort -u || true)
    if [ -n "$hits" ]; then
        echo "!! у лозі є помилки мода:"
        echo "$hits"
        status=1
    fi
    adv=$(grep -c "Loaded [0-9]* advancements" "$LOG" || true)
    echo "   досягнень завантажено (рядків у лозі): $adv"
fi

if [ "$status" -eq 0 ]; then
    echo "== OK: сервер запустився, помилок мода в лозі немає"
fi
exit $status
