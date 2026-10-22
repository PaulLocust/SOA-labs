#!/bin/sh
# Запуск в фоне: sh deploy/start.sh [flats] [agency] [client] (без аргументов - все три).
# Перед запуском в серверы копируются артефакты из artifacts/.
set -eu
. "$(dirname "$0")/env.sh"
umask 077

if [ -z "${KEYSTORE_PASSWORD:-}" ] || [ ! -d "$JETTY_BASE" ] || [ ! -d "$WILDFLY_HOME" ]; then
    echo "Сначала выполните: sh deploy/setup.sh" >&2
    exit 1
fi
mkdir -p "$LOG_DIR" "$PID_DIR"

is_running() { # name
    [ -f "$PID_DIR/$1.pid" ] && kill -0 "$(cat "$PID_DIR/$1.pid")" 2>/dev/null
}

require_artifact() {
    [ -f "$ARTIFACTS_DIR/$1" ] || { echo "Нет $ARTIFACTS_DIR/$1 - соберите проект (sh deploy/build.sh)" >&2; exit 1; }
}

wait_ready() { # name url
    if ! command -v curl >/dev/null 2>&1; then
        echo "$1 запущен, лог: $LOG_DIR/$1.log"
        return
    fi
    i=0
    while [ $i -lt 120 ]; do
        if ! is_running "$1"; then
            echo "$1 завершился при запуске, см. $LOG_DIR/$1.log" >&2
            tail -n 30 "$LOG_DIR/$1.log" >&2
            exit 1
        fi
        if [ "$(curl -sk -o /dev/null -w '%{http_code}' "$2" || true)" != "000" ]; then
            echo "$1 готов: $2"
            return
        fi
        sleep 1
        i=$((i + 1))
    done
    echo "$1 не ответил за 120 с, см. $LOG_DIR/$1.log" >&2
}

start_flats() {
    if is_running flats; then echo "flats уже запущен"; return; fi
    require_artifact api.war
    rm -rf "$JETTY_BASE/webapps/api" "$JETTY_BASE/webapps/api.war"
    cp "$ARTIFACTS_DIR/api.war" "$JETTY_BASE/webapps/api.war"
    # Настройки TLS - в файле с правами 600, а не в аргументах: аргументы любого процесса видны всем через ps.
    # sniHostCheck=false: иначе Jetty отклонит запрос, если имя хоста не совпадает с CN сертификата.
    cat > "$JETTY_BASE/start.d/lab-ssl.ini" <<EOF
jetty.ssl.host=$BIND_ADDRESS
jetty.ssl.port=$FLATS_PORT
jetty.ssl.sniHostCheck=false
jetty.sslContext.keyStorePath=$KEYSTORE_DIR/flats.p12
jetty.sslContext.keyStoreType=PKCS12
jetty.sslContext.keyStorePassword=$KEYSTORE_PASSWORD
jetty.sslContext.keyManagerPassword=$KEYSTORE_PASSWORD
EOF
    # shellcheck disable=SC2086
    (cd "$JETTY_BASE" && exec nohup "$JAVA" $JETTY_JAVA_OPTS -jar "$JETTY_HOME/start.jar" \
        > "$LOG_DIR/flats.log" 2>&1 < /dev/null) &
    echo $! > "$PID_DIR/flats.pid"
    wait_ready flats "https://localhost:$FLATS_PORT/api/flats"
}

start_agency() {
    if is_running agency; then echo "agency уже запущен"; return; fi
    require_artifact agency.war
    rm -f "$WILDFLY_HOME/standalone/deployments/agency.war"*
    cp "$ARTIFACTS_DIR/agency.war" "$WILDFLY_HOME/standalone/deployments/agency.war"
    JDK_HOME=$("$JAVA" -XshowSettings:properties -version 2>&1 | sed -n 's/^ *java\.home = //p' | tr -d '\r')
    # Пароль хранилища WildFly берёт из standalone.xml (права 600), в аргументах его нет
    JAVA_HOME="$JDK_HOME" \
    JAVA_OPTS="$WILDFLY_JAVA_OPTS -Djava.net.preferIPv4Stack=true -Djava.awt.headless=true -Djboss.modules.system.pkgs=org.jboss.byteman" \
    LAUNCH_JBOSS_IN_BACKGROUND=1 \
    JBOSS_PIDFILE="$PID_DIR/agency.pid" \
        nohup sh "$WILDFLY_HOME/bin/standalone.sh" \
        -Djboss.bind.address="$BIND_ADDRESS" \
        -Djboss.https.port="$AGENCY_PORT" \
        -Djboss.management.http.port="$WILDFLY_MGMT_PORT" \
        -Djboss.bind.address.management=127.0.0.1 \
        -Dlab.txn.recovery.port="$WILDFLY_TXN_RECOVERY_PORT" \
        -Dlab.txn.status.port="$WILDFLY_TXN_STATUS_PORT" \
        -Dflats.service.url="https://$SERVICES_HOST:$FLATS_PORT/api" \
        > "$LOG_DIR/agency.log" 2>&1 < /dev/null &
    # PID java-процесса записывает сам standalone.sh
    i=0
    while [ ! -s "$PID_DIR/agency.pid" ] && [ $i -lt 30 ]; do sleep 1; i=$((i + 1)); done
    wait_ready agency "https://localhost:$AGENCY_PORT/agency/get-most-expensive/1/2/3"
}

start_client() {
    if is_running client; then echo "client уже запущен"; return; fi
    require_artifact client.jar
    # Настройки - через переменные окружения (их видит только владелец процесса), см. application.properties
    # shellcheck disable=SC2086
    CLIENT_PORT="$CLIENT_PORT" BIND_ADDRESS="$BIND_ADDRESS" KEYSTORE_PASSWORD="$KEYSTORE_PASSWORD" \
    CLIENT_KEYSTORE="$KEYSTORE_DIR/client.p12" CLIENT_TRUSTSTORE="$KEYSTORE_DIR/client-truststore.p12" \
    FLATS_ORIGIN="https://$SERVICES_HOST:$FLATS_PORT" AGENCY_ORIGIN="https://$SERVICES_HOST:$AGENCY_PORT" \
        nohup "$JAVA" $CLIENT_JAVA_OPTS -jar "$ARTIFACTS_DIR/client.jar" \
        > "$LOG_DIR/client.log" 2>&1 < /dev/null &
    echo $! > "$PID_DIR/client.pid"
    wait_ready client "https://localhost:$CLIENT_PORT/"
}

[ $# -eq 0 ] && set -- flats agency client
for component in "$@"; do
    case "$component" in
        flats) start_flats ;;
        agency) start_agency ;;
        client) start_client ;;
        *) echo "Неизвестный компонент: $component (flats | agency | client)" >&2; exit 1 ;;
    esac
done

cat <<EOF

Сервис 1 (Jetty):   https://localhost:$FLATS_PORT/api/flats
Сервис 2 (WildFly): https://localhost:$AGENCY_PORT/agency/find-with-balcony/true/true
Клиент:             https://localhost:$CLIENT_PORT/
EOF
