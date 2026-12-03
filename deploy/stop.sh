#!/bin/sh
. "$(dirname "$0")/common.sh"
if [ "$#" -eq 0 ]; then
    set -- haproxy agency2 agency1 flats consul
fi
for node in "$@"; do
    case "$node" in
        haproxy|agency1|agency2|flats|consul) ;;
        *) echo "Неизвестный процесс: $node" >&2; exit 1 ;;
    esac
    pidfile="$RUNTIME/pids/$node.pid"
    if [ -s "$pidfile" ]; then
        kill -TERM "$(cat "$pidfile")" 2>/dev/null || true
        for i in 1 2 3 4 5 6 7 8 9 10; do
            [ -s "$pidfile" ] || break
            sleep 1
        done
        [ ! -s "$pidfile" ] || { echo "$node ещё останавливается" >&2; exit 1; }
    fi
done
