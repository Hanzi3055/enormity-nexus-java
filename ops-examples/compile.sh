#!/usr/bin/env bash
set -euo pipefail

SRC_ROOT="/opt/enormity-build/src/com/tour"
LIVE_ROOT="/opt/CloudPatrol/appFile/web/ROOT/WEB-INF/classes/com/tour"
TOMCAT_ROOT="/opt/tomcat/apache-tomcat-9.0.95/webapps/ROOT/WEB-INF/classes/com/tour"
CP="/opt/tomcat/apache-tomcat-9.0.95/webapps/ROOT/WEB-INF/lib/*:/opt/tomcat/apache-tomcat-9.0.95/webapps/ROOT/WEB-INF/classes"
TOKEN_HEADER="${TOKEN_HEADER:-}"
HISTORY_PDF_QUERY="${HISTORY_PDF_QUERY:-}"
ATTENDANCE_XLSX_QUERY="${ATTENDANCE_XLSX_QUERY:-}"

echo "Copying Enormity Java sources to CloudPatrol live class tree..."
for dir in controller env nexus service util; do
  if [ -d "$SRC_ROOT/$dir" ]; then
    mkdir -p "$LIVE_ROOT/$dir"
    cp "$SRC_ROOT/$dir"/*.java "$LIVE_ROOT/$dir/" 2>/dev/null || true
  fi
done

echo "Building compile file list..."
docker ps --format '{{.Names}}' | grep -qx 'cloudpatrol-web'
docker exec cloudpatrol-web bash -lc "find '$TOMCAT_ROOT/controller' '$TOMCAT_ROOT/env' '$TOMCAT_ROOT/nexus' '$TOMCAT_ROOT/service' '$TOMCAT_ROOT/util' -name '*.java' 2>/dev/null | grep -E 'Nexus|Enormity|PatrolRequest|ResponseBuilder|PdfController|ExportController|InitFileEnvironmentPostProcessor' > /tmp/enormity-compile-files.txt"

echo "Compiling Enormity Java sources inside cloudpatrol-web..."
docker exec cloudpatrol-web bash -lc "javac -cp '$CP' -d /opt/tomcat/apache-tomcat-9.0.95/webapps/ROOT/WEB-INF/classes \$(cat /tmp/enormity-compile-files.txt) 2>&1"

echo "Restarting cloudpatrol-web..."
docker restart cloudpatrol-web >/dev/null
sleep 20

PORTAL_CODE="$(curl -s http://127.0.0.1:5050/ -o /dev/null -w '%{http_code}')"
echo "Portal: $PORTAL_CODE"
if [ "$PORTAL_CODE" != "200" ]; then
  echo "Portal smoke test failed."
  exit 1
fi

if [ -n "$TOKEN_HEADER" ] && [ -n "$HISTORY_PDF_QUERY" ]; then
  echo "Running authenticated OEM export smoke..."
  if [ -n "$ATTENDANCE_XLSX_QUERY" ]; then
    TOKEN_HEADER="$TOKEN_HEADER" HISTORY_PDF_QUERY="$HISTORY_PDF_QUERY" ATTENDANCE_XLSX_QUERY="$ATTENDANCE_XLSX_QUERY" \
      /opt/enormity-build/scripts/export-regression.sh
  else
    TOKEN_HEADER="$TOKEN_HEADER" HISTORY_PDF_QUERY="$HISTORY_PDF_QUERY" \
      /opt/enormity-build/scripts/export-regression.sh
  fi
else
  echo "Skipping authenticated OEM export smoke. Provide TOKEN_HEADER and HISTORY_PDF_QUERY to enable it."
fi

echo "Java compile/deploy passed."
