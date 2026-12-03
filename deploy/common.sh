#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
ROOT=$PWD
RUNTIME=$ROOT/runtime
[ ! -f .env ] || . ./.env

: "${WILDFLY_HOME:=$RUNTIME/wildfly-41.0.1.Final}"
: "${WILDFLY_CONFIG:=$WILDFLY_HOME/standalone/configuration/standalone.xml}"
: "${CONSUL_BIN:=$RUNTIME/bin/consul}"
: "${HAPROXY_BIN:=$RUNTIME/bin/haproxy}"
: "${FLATS_PORT:=24811}" "${AGENCY_PORT:=24812}"
: "${AGENCY1_PORT:=24821}" "${AGENCY2_PORT:=24822}"
: "${CONSUL_PORT:=24830}" "${EJB_POOL_MAX:=16}"
: "${CONSUL_CLUSTER_PORT:=24831}" "${CONSUL_LAN_PORT:=24832}" "${CONSUL_WAN_PORT:=24833}"
export FLATS_PORT AGENCY_PORT AGENCY1_PORT AGENCY2_PORT EJB_POOL_MAX
CONSUL_URL=http://127.0.0.1:$CONSUL_PORT
export CONSUL_URL

if [ -z "${JAVA_HOME:-}" ]; then
    JAVA_HOME=$(java -Xmx64m -XshowSettings:properties -version 2>&1 |
        sed -n 's/^ *java\.home = //p')
fi
export JAVA_HOME
export JDK_JAVA_OPTIONS="-Xmx64m -XX:CompressedClassSpaceSize=32m"
