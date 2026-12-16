#!/usr/bin/env bash
set -euo pipefail

LISTEN_PORT="${PORT:-8080}"
SERVER_XML="/usr/local/tomcat/conf/server.xml"

# Disable Tomcat's unused 8005 TCP shutdown listener so Render only sees 0.0.0.0:${LISTEN_PORT}
sed -i -E 's|<Server port="[0-9-]+" shutdown="SHUTDOWN">|<Server port="-1" shutdown="SHUTDOWN">|g' "${SERVER_XML}"

# Ensure Tomcat's HTTP/1.1 connector binds 0.0.0.0:${PORT} (idempotent across restarts;
# avoids matching commented-out connectors such as AJP address="::1").
sed -i -E "s|<Connector port=\"[0-9]+\"([[:space:]]+address=\"[^\"]+\")?[[:space:]]+protocol=\"HTTP/1.1\"|<Connector port=\"${LISTEN_PORT}\" address=\"0.0.0.0\" protocol=\"HTTP/1.1\"|g" "${SERVER_XML}"

if ! grep -q "<Connector port=\"${LISTEN_PORT}\" address=\"0.0.0.0\" protocol=\"HTTP/1.1\"" "${SERVER_XML}"; then
    echo "[AgriCare] ERROR: Failed to configure Tomcat HTTP connector on 0.0.0.0:${LISTEN_PORT}" >&2
    exit 1
fi

mkdir -p "${AGRICARE_UPLOAD_DIR:-/tmp/agricare-uploads}"

# Cap JVM heap safely for 512 MB container tiers while leaving room for ONNX Runtime native memory
if [[ "${CATALINA_OPTS:-}" != *"-Xmx"* ]] && [[ "${JAVA_OPTS:-}" != *"-Xmx"* ]]; then
    export CATALINA_OPTS="${CATALINA_OPTS:-} -Xms64m -Xmx256m"
fi
export CATALINA_OPTS="${CATALINA_OPTS:-} -Djava.awt.headless=true"

echo "[AgriCare] Starting Apache Tomcat on 0.0.0.0:${LISTEN_PORT}"
exec /usr/local/tomcat/bin/catalina.sh run
