#!/usr/bin/env bash
set -euo pipefail

LISTEN_PORT="${PORT:-8080}"
SERVER_XML="/usr/local/tomcat/conf/server.xml"

# Update Tomcat HTTP connector port to match Render's dynamic $PORT
sed -i "s/port=\"8080\"/port=\"${LISTEN_PORT}\"/g" "${SERVER_XML}"

mkdir -p "${AGRICARE_UPLOAD_DIR:-/tmp/agricare-uploads}"

exec /usr/local/tomcat/bin/catalina.sh run
