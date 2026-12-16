#!/usr/bin/env bash
set -euo pipefail

LISTEN_PORT="${PORT:-8080}"
SERVER_XML="/usr/local/tomcat/conf/server.xml"

# Ensure Tomcat's HTTP/1.1 connector binds 0.0.0.0:${PORT} (idempotent across restarts)
if grep -q 'address="' "${SERVER_XML}"; then
    sed -i -E "s|<Connector port=\"[0-9]+\" address=\"[^\"]+\"|<Connector port=\"${LISTEN_PORT}\" address=\"0.0.0.0\"|g" "${SERVER_XML}"
else
    sed -i -E "s|<Connector port=\"[0-9]+\" protocol=\"HTTP/1.1\"|<Connector port=\"${LISTEN_PORT}\" address=\"0.0.0.0\" protocol=\"HTTP/1.1\"|g" "${SERVER_XML}"
fi

mkdir -p "${AGRICARE_UPLOAD_DIR:-/tmp/agricare-uploads}"

# Cap JVM heap safely for 512 MB container tiers while leaving room for ONNX Runtime native memory
if [[ "${CATALINA_OPTS:-}" != *"-Xmx"* ]] && [[ "${JAVA_OPTS:-}" != *"-Xmx"* ]]; then
    export CATALINA_OPTS="${CATALINA_OPTS:-} -Xms64m -Xmx256m"
fi
export CATALINA_OPTS="${CATALINA_OPTS:-} -Djava.awt.headless=true"

echo "[AgriCare] Starting Apache Tomcat on 0.0.0.0:${LISTEN_PORT}"
exec /usr/local/tomcat/bin/catalina.sh run
