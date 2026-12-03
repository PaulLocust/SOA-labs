#!/bin/sh
. "$(dirname "$0")/common.sh"
umask 077
: "${KEYSTORE_PASSWORD:?Сначала запустите sh deploy/setup.sh}"
export KEYSTORE_PASSWORD TLS_DIR="$RUNTIME/tls"

launch() {
    node=$1
    shift
    pidfile="$RUNTIME/pids/$node.pid"
    if [ -s "$pidfile" ] && kill -0 "$(cat "$pidfile")" 2>/dev/null; then
        echo "$node уже запущен"
        return
    fi
    daemon -f -p "$pidfile" -o "$RUNTIME/logs/$node.log" "$@"
    echo "$node запущен"
}

wildfly() (
    name=$1 service=$2 https=$3 management=$4 recovery=$5 status=$6
    base="$RUNTIME/$name"
    ear="$ROOT/artifacts/$service-ear.ear"
    [ -r "$ear" ] || { echo "Не найден $ear" >&2; exit 1; }
    mkdir -p "$base/deployments"
    if [ ! -s "$RUNTIME/pids/$name.pid" ]; then
        cp "$ear" "$base/deployments/"
    fi
    SERVICE_HOST=$name
    [ "$name" != flats ] || SERVICE_HOST=127.0.0.1
    export SERVICE_HOST
    export LAUNCH_JBOSS_IN_BACKGROUND=true
    JAVA_OPTS="${WILDFLY_JAVA_OPTS:--Xms48m -Xmx192m -XX:MaxMetaspaceSize=176m -XX:CompressedClassSpaceSize=32m -XX:ReservedCodeCacheSize=48m -XX:ActiveProcessorCount=2 -XX:+UseSerialGC}"
    export JAVA_OPTS
    launch "$name" sh "$WILDFLY_HOME/bin/standalone.sh" \
        -b=127.0.0.1 -bmanagement=127.0.0.1 \
        -Djboss.msc.max.container.threads=4 -Dorg.jboss.server.bootstrap.maxThreads=4 \
        -Dorg.jboss.as.server-service.core.threads=2 -Dorg.jboss.as.server-service.max.threads=12 \
        -Djava.net.preferIPv4Stack=true \
        "-Djboss.server.base.dir=$base" "-Djboss.node.name=$name" \
        "-Djboss.https.port=$https" "-Djboss.management.http.port=$management" \
        "-Djboss.txn.recovery.port=$recovery" "-Djboss.txn.status.port=$status"
)

start() {
    case "$1" in
        consul) launch consul "$CONSUL_BIN" agent "-config-file=$RUNTIME/consul.hcl" ;;
        flats) wildfly flats flats "$FLATS_PORT" 24835 24836 24837 ;;
        agency1) wildfly agency1 agency "$AGENCY1_PORT" 24838 24839 24840 ;;
        agency2) wildfly agency2 agency "$AGENCY2_PORT" 24841 24842 24843 ;;
        haproxy) (cd "$TLS_DIR" && launch haproxy "$HAPROXY_BIN" -f "$ROOT/deploy/haproxy.cfg") ;;
        *) echo "Неизвестный процесс: $1" >&2; exit 1 ;;
    esac
}
if [ "$#" -eq 0 ]; then
    set -- consul flats agency1 agency2 haproxy
fi
for node in "$@"; do start "$node"; done
