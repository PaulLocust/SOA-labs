# Настройки развёртывания (подключается остальными скриптами). Секреты здесь не хранятся - они в deploy/.env.
# Порты на helios общие для всех пользователей: если какой-то занят (sockstat -4 -l | grep :<порт>), поменяйте его.

LAB_HOME=${LAB_HOME:-$(cd "$(dirname "$0")/.." && pwd)}
# Git Bash на Windows: Java нужны пути вида D:/...
if command -v cygpath >/dev/null 2>&1; then LAB_HOME=$(cygpath -m "$LAB_HOME"); fi

JAVA=${JAVA:-java}
# На helios JVM без -Xmx не стартует (пытается зарезервировать ~30 ГБ кучи сверх лимита процесса).
# JAVA_TOOL_OPTIONS действует и на keytool/jboss-cli; явный -Xmx сервисов его перекрывает.
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:--Xmx256m}"

FLATS_PORT=${FLATS_PORT:-24811}                  # https://<host>:FLATS_PORT/api
AGENCY_PORT=${AGENCY_PORT:-24812}                # https://<host>:AGENCY_PORT/agency
CLIENT_PORT=${CLIENT_PORT:-24813}                # https://<host>:CLIENT_PORT/
WILDFLY_MGMT_PORT=${WILDFLY_MGMT_PORT:-24814}    # консоль управления WildFly, только 127.0.0.1
WILDFLY_TXN_RECOVERY_PORT=${WILDFLY_TXN_RECOVERY_PORT:-24815}
WILDFLY_TXN_STATUS_PORT=${WILDFLY_TXN_STATUS_PORT:-24816}

# 127.0.0.1 - доступ только с самого helios (в т.ч. через SSH-туннель); 0.0.0.0 - со всех интерфейсов
BIND_ADDRESS=${BIND_ADDRESS:-127.0.0.1}
SERVICES_HOST=${SERVICES_HOST:-localhost}
CERT_EXTRA_SAN=${CERT_EXTRA_SAN:-dns:helios,dns:helios.cs.ifmo.ru,dns:se.ifmo.ru}

JETTY_VERSION=${JETTY_VERSION:-12.1.14}
WILDFLY_VERSION=${WILDFLY_VERSION:-41.0.1.Final}
JETTY_URL=${JETTY_URL:-https://repo.maven.apache.org/maven2/org/eclipse/jetty/jetty-home/$JETTY_VERSION/jetty-home-$JETTY_VERSION.tar.gz}
WILDFLY_URL=${WILDFLY_URL:-https://github.com/wildfly/wildfly/releases/download/$WILDFLY_VERSION/wildfly-$WILDFLY_VERSION.tar.gz}

# На helios действуют лимиты памяти на процесс
JETTY_JAVA_OPTS=${JETTY_JAVA_OPTS:--Xms32m -Xmx192m -XX:MaxMetaspaceSize=128m -XX:+UseSerialGC}
WILDFLY_JAVA_OPTS=${WILDFLY_JAVA_OPTS:--Xms64m -Xmx384m -XX:MetaspaceSize=96m -XX:MaxMetaspaceSize=256m -XX:+UseSerialGC}
CLIENT_JAVA_OPTS=${CLIENT_JAVA_OPTS:--Xms32m -Xmx160m -XX:MaxMetaspaceSize=128m -XX:+UseSerialGC}

DIST_DIR=$LAB_HOME/.dist
ARTIFACTS_DIR=$LAB_HOME/artifacts
RUNTIME_DIR=$LAB_HOME/runtime
JETTY_HOME=$RUNTIME_DIR/jetty-home-$JETTY_VERSION
JETTY_BASE=$RUNTIME_DIR/jetty-base
WILDFLY_HOME=$RUNTIME_DIR/wildfly-$WILDFLY_VERSION
KEYSTORE_DIR=$RUNTIME_DIR/keystore
LOG_DIR=$RUNTIME_DIR/logs
PID_DIR=$RUNTIME_DIR/run

SECRETS_FILE=$LAB_HOME/deploy/.env
if [ -f "$SECRETS_FILE" ]; then
    . "$SECRETS_FILE"
fi
