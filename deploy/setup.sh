#!/bin/sh
# Однократная подготовка: Jetty, WildFly, пароль и самоподписанные сертификаты.
# Повторный запуск пропускает сделанные шаги; FORCE=1 - пересоздать всё.
set -eu
. "$(dirname "$0")/env.sh"
umask 077

log() { printf '\n==> %s\n' "$*"; }

download() { # url -> stdout
    if command -v curl >/dev/null 2>&1; then
        curl -fsSL --retry 3 "$1"
    else
        fetch -q -o - "$1"
    fi
}

# Архив распаковывается на лету и на диске не хранится (на helios квота ~1 ГБ).
# Без интернета: положите архив в .dist/ - тогда будет взят он.
unpack() { # url archive target-dir
    if [ -d "$3" ] && [ "${FORCE:-0}" != 1 ]; then
        echo "$3 уже есть"
        return
    fi
    rm -rf "$3"
    mkdir -p "$RUNTIME_DIR"
    if [ -f "$DIST_DIR/$2" ]; then
        (umask 022 && tar -xzf - -C "$RUNTIME_DIR" < "$DIST_DIR/$2")
    else
        download "$1" | (umask 022 && tar -xzf - -C "$RUNTIME_DIR")
    fi
}

log "Java"
"$JAVA" -version 2>&1 | head -1
JAVA_MAJOR=$("$JAVA" -XshowSettings:properties -version 2>&1 | sed -n 's/^ *java\.specification\.version = //p' | tr -d '\r' | cut -d. -f1)
if [ "${JAVA_MAJOR:-0}" -lt 17 ]; then
    echo "Нужна Java 17+, найдена $JAVA_MAJOR. Укажите путь: JAVA=/путь/к/java sh deploy/setup.sh" >&2
    exit 1
fi
# на FreeBSD /usr/local/bin/java - обёртка, поэтому каталог JDK берём из java.home
JDK_HOME=$("$JAVA" -XshowSettings:properties -version 2>&1 | sed -n 's/^ *java\.home = //p' | tr -d '\r')
KEYTOOL="$JDK_HOME/bin/keytool"

log "Пароль хранилищ ключей ($SECRETS_FILE)"
if [ -z "${KEYSTORE_PASSWORD:-}" ]; then
    KEYSTORE_PASSWORD=$(od -An -N18 -tx1 /dev/urandom | tr -d ' \n')
    printf 'KEYSTORE_PASSWORD=%s\n' "$KEYSTORE_PASSWORD" > "$SECRETS_FILE"
    echo "сгенерирован"
else
    echo "уже есть"
fi
chmod 600 "$SECRETS_FILE"
# keytool читает пароль из переменной окружения (-storepass:env), чтобы он не попал в список процессов
export KEYSTORE_PASSWORD

log "Jetty $JETTY_VERSION"
unpack "$JETTY_URL" "jetty-home-$JETTY_VERSION.tar.gz" "$JETTY_HOME"

log "WildFly $WILDFLY_VERSION"
unpack "$WILDFLY_URL" "wildfly-$WILDFLY_VERSION.tar.gz" "$WILDFLY_HOME"

log "Сертификаты ($KEYSTORE_DIR)"
mkdir -p "$KEYSTORE_DIR"
chmod 700 "$KEYSTORE_DIR"
SAN="dns:localhost,ip:127.0.0.1,dns:$(hostname)"
[ -n "$CERT_EXTRA_SAN" ] && SAN="$SAN,$CERT_EXTRA_SAN"
for name in flats agency client; do
    if [ -f "$KEYSTORE_DIR/$name.p12" ] && [ -f "$KEYSTORE_DIR/$name.crt" ] && [ "${FORCE:-0}" != 1 ]; then
        echo "$name.p12 уже есть"
        continue
    fi
    rm -f "$KEYSTORE_DIR/$name.p12" "$KEYSTORE_DIR/$name.crt"
    "$KEYTOOL" -genkeypair -alias "$name" -keyalg RSA -keysize 2048 -validity 825 \
        -dname "CN=localhost, OU=SOA lab2 $name, O=ITMO, C=RU" -ext "SAN=$SAN" \
        -keystore "$KEYSTORE_DIR/$name.p12" -storetype PKCS12 \
        -storepass:env KEYSTORE_PASSWORD -keypass:env KEYSTORE_PASSWORD
    "$KEYTOOL" -exportcert -rfc -alias "$name" -keystore "$KEYSTORE_DIR/$name.p12" \
        -storepass:env KEYSTORE_PASSWORD -file "$KEYSTORE_DIR/$name.crt"
done

# agency-truststore: WildFly доверяет Jetty; client-truststore: клиент доверяет обоим сервисам
make_truststore() { # file cert...
    store=$1
    shift
    rm -f "$store"
    for name in "$@"; do
        "$KEYTOOL" -importcert -noprompt -alias "$name" -file "$KEYSTORE_DIR/$name.crt" \
            -keystore "$store" -storetype PKCS12 -storepass:env KEYSTORE_PASSWORD >/dev/null
    done
}
make_truststore "$KEYSTORE_DIR/agency-truststore.p12" flats
make_truststore "$KEYSTORE_DIR/client-truststore.p12" flats agency

log "Jetty base: только HTTPS-коннектор (модуль http не подключается)"
if [ ! -d "$JETTY_BASE/start.d" ] || [ "${FORCE:-0}" = 1 ]; then
    rm -rf "$JETTY_BASE"
    mkdir -p "$JETTY_BASE/webapps"
    (cd "$JETTY_BASE" && "$JAVA" -jar "$JETTY_HOME/start.jar" --add-modules=ssl,https,ee11-deploy)
else
    echo "уже настроен"
fi

log "WildFly: свой сертификат, HTTP-listener удалён"
if ! grep -q labKS "$WILDFLY_HOME/standalone/configuration/standalone.xml"; then
    CLI="$RUNTIME_DIR/wildfly-configure.cli"
    cat > "$CLI" <<EOF
embed-server --server-config=standalone.xml --std-out=discard
batch
/subsystem=elytron/key-store=labKS:add(path="$KEYSTORE_DIR/agency.p12", type=PKCS12, credential-reference={clear-text="$KEYSTORE_PASSWORD"})
/subsystem=elytron/key-manager=labKM:add(key-store=labKS, credential-reference={clear-text="$KEYSTORE_PASSWORD"})
/subsystem=elytron/server-ssl-context=labSSC:add(key-manager=labKM, protocols=["TLSv1.3","TLSv1.2"])
/subsystem=undertow/server=default-server/https-listener=https:write-attribute(name=ssl-context, value=labSSC)
/subsystem=remoting/http-connector=http-remoting-connector:write-attribute(name=connector-ref, value=https)
/subsystem=undertow/server=default-server/http-listener=default:remove
/socket-binding-group=standard-sockets/socket-binding=txn-recovery-environment:write-attribute(name=port, value="\${lab.txn.recovery.port:4712}")
/socket-binding-group=standard-sockets/socket-binding=txn-status-manager:write-attribute(name=port, value="\${lab.txn.status.port:4713}")
/system-property=flats.service.truststore:add(value="$KEYSTORE_DIR/agency-truststore.p12")
/system-property=flats.service.truststore.password:add(value="$KEYSTORE_PASSWORD")
run-batch
stop-embedded-server
EOF
    JAVA_HOME="$JDK_HOME" sh "$WILDFLY_HOME/bin/jboss-cli.sh" --file="$CLI"
    rm -f "$CLI"
    # в standalone.xml (и его истории) теперь лежит пароль
    chmod -R go-rwx "$WILDFLY_HOME/standalone/configuration"
else
    echo "уже настроен"
fi

log "Готово. Запуск: sh deploy/start.sh"
