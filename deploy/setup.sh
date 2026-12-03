#!/bin/sh
. "$(dirname "$0")/common.sh"
umask 077

for file in "$WILDFLY_CONFIG" "$WILDFLY_HOME/bin/standalone.sh"; do
    [ -r "$file" ] || { echo "Не найден $file" >&2; exit 1; }
done
for bin in "$CONSUL_BIN" "$HAPROXY_BIN" "$JAVA_HOME/bin/java"; do
    [ -x "$bin" ] || { echo "Не найден $bin" >&2; exit 1; }
done

mkdir -p "$RUNTIME/tls" "$RUNTIME/logs" "$RUNTIME/pids" "$RUNTIME/consul"
if [ ! -f .env ]; then
    cp deploy/.env.example .env
fi
if [ -z "${KEYSTORE_PASSWORD:-}" ]; then
    KEYSTORE_PASSWORD=$(openssl rand -hex 24)
    printf '\nKEYSTORE_PASSWORD=%s\n' "$KEYSTORE_PASSWORD" >> .env
fi
chmod 600 .env
export KEYSTORE_PASSWORD

cd "$RUNTIME/tls"
if [ ! -f trust.p12 ]; then
    openssl req -x509 -newkey rsa:2048 -noenc -days 365 -keyout server.key -out server.crt \
        -subj /CN=localhost -addext 'subjectAltName=DNS:localhost,IP:127.0.0.1'
    openssl pkcs12 -export -in server.crt -inkey server.key -name server \
        -out server.p12 -passout env:KEYSTORE_PASSWORD
    cat server.crt server.key > server.pem
    "$JAVA_HOME/bin/keytool" -J-Xmx64m -importcert -noprompt -storetype PKCS12 -alias server \
        -file server.crt -keystore trust.p12 -storepass:env KEYSTORE_PASSWORD
fi
cd "$ROOT"
export TLS_DIR="$RUNTIME/tls"

BASE="$RUNTIME/flats"
mkdir -p "$BASE/configuration"
cp "$WILDFLY_HOME/standalone/configuration/logging.properties" "$BASE/configuration/"
if [ ! -f "$BASE/configuration/standalone.xml" ]; then
    cp "$WILDFLY_CONFIG" "$BASE/configuration/standalone.xml"
fi
if ! grep -q lab-pool "$BASE/configuration/standalone.xml"; then
    JAVA_OPTS="-Xms32m -Xmx160m -XX:ActiveProcessorCount=2 -Djboss.server.base.dir=$BASE -Djboss.server.config.dir=$BASE/configuration" \
        sh "$WILDFLY_HOME/bin/jboss-cli.sh" --file="$ROOT/deploy/wildfly.cli"
fi
for node in agency1 agency2; do
    mkdir -p "$RUNTIME/$node/configuration"
    cp "$BASE/configuration/standalone.xml" "$RUNTIME/$node/configuration/standalone.xml"
    cp "$BASE/configuration/logging.properties" "$RUNTIME/$node/configuration/"
done
for node in flats agency1 agency2; do
    for realm in mgmt-users mgmt-groups application-users application-roles; do
        file="$RUNTIME/$node/configuration/$realm.properties"
        [ -f "$file" ] || touch "$file"
    done
done

cat > "$RUNTIME/consul.hcl" <<EOF
server = true
bootstrap_expect = 1
node_name = "soa-$(id -un)"
data_dir = "$RUNTIME/consul"
bind_addr = "127.0.0.1"
client_addr = "127.0.0.1"
ui_config {
  enabled = true
}
ports {
  http = $CONSUL_PORT
  server = $CONSUL_CLUSTER_PORT
  serf_lan = $CONSUL_LAN_PORT
  serf_wan = $CONSUL_WAN_PORT
  dns = -1
  grpc = -1
  grpc_tls = -1
}
tls {
  defaults {
    ca_file = "$TLS_DIR/server.crt"
  }
}
enable_agent_tls_for_checks = true
EOF
"$CONSUL_BIN" validate "$RUNTIME/consul.hcl"
(cd "$TLS_DIR" && "$HAPROXY_BIN" -c -f "$ROOT/deploy/haproxy.cfg")
