#!/bin/sh
. "$(dirname "$0")/common.sh"
for node in consul flats agency1 agency2 haproxy; do
    pidfile="$RUNTIME/pids/$node.pid"
    if [ -s "$pidfile" ] && kill -0 "$(cat "$pidfile")" 2>/dev/null; then
        printf '%-8s pid %s\n' "$node" "$(cat "$pidfile")"
    else
        printf '%-8s stopped\n' "$node"
    fi
done
printf 'flats HTTPS: '
curl -s --max-time 3 --cacert "$RUNTIME/tls/server.crt" -o /dev/null -w '%{http_code}\n' \
    "https://127.0.0.1:$FLATS_PORT/api/flats?pageSize=1" || true
printf 'agency HTTPS: '
curl -s --max-time 3 --cacert "$RUNTIME/tls/server.crt" -o /dev/null -w '%{http_code}\n' \
    "https://127.0.0.1:$AGENCY_PORT/agency/find-with-balcony/true/true" || true
