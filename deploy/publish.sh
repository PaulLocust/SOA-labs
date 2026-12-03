#!/bin/sh
. "$(dirname "$0")/common.sh"
site="$HOME/public_html/soa-lab"
mkdir -p "$site"
chmod 755 "$site"
for file in .htaccess index.html app.js styles.css proxy.php; do
    install -m 644 "frontend/$file" "$site/$file"
done
install -m 644 "$RUNTIME/tls/server.crt" "$site/server.crt"
printf '<?php return ["flats" => %s, "agency" => %s];\n' \
    "$FLATS_PORT" "$AGENCY_PORT" > "$site/ports.php"
chmod 644 "$site/ports.php"
