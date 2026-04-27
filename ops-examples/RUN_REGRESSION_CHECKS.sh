#!/usr/bin/env bash
set -u

PORTAL_URL="${PORTAL_URL:-http://127.0.0.1:5050}"
SIDECAR_URL="${SIDECAR_URL:-http://127.0.0.1:3100}"

echo "=== PM2 ==="
if command -v pm2 >/dev/null 2>&1; then
  pm2 list
else
  echo "pm2 not found"
fi

echo "=== PORTAL ==="
curl -s "$PORTAL_URL/" -o /dev/null -w "portal=%{http_code} ttfb=%{time_starttransfer}s total=%{time_total}s\n"

echo "=== SIDECAR HEALTH ==="
curl -s "$SIDECAR_URL/api/enormity/health" | python3 -m json.tool 2>/dev/null || curl -s "$SIDECAR_URL/api/enormity/health"

echo "=== JWT TOKEN ==="
if [ -f /opt/enormity-sidecar/.env ]; then
  KEY="$(grep '^ENORMITY_API_KEYS=' /opt/enormity-sidecar/.env | cut -d= -f2 | cut -d, -f1 | tr -d ' ')"
  TOKEN="$(curl -s -X POST "$SIDECAR_URL/api/enormity/auth/token" \
    -H 'Content-Type: application/json' \
    -d "{\"apiKey\":\"$KEY\"}" \
    | python3 -c 'import sys,json; print(json.load(sys.stdin).get("data",{}).get("token",""))' 2>/dev/null)"
  if [ -n "$TOKEN" ]; then
    echo "token=acquired"
    for endpoint in \
      "patrol/summary" \
      "guards/efficiency" \
      "devices/status" \
      "reports/scorecard" \
      "audit/logs"; do
      status="$(curl -s -o /dev/null -w '%{http_code}' -H "Authorization: Bearer $TOKEN" "$SIDECAR_URL/api/enormity/$endpoint")"
      echo "$status /api/enormity/$endpoint"
    done
  else
    echo "token=failed"
  fi
else
  echo "sidecar .env not found"
fi

echo "=== NGINX ==="
nginx -t 2>&1

echo "=== OEM EXPORT REGRESSION ==="
/opt/enormity-build/VERIFY_OEM_EXPORTS.sh

echo "=== OPERATOR SETUP REGRESSION ==="
/opt/enormity-build/scripts/VERIFY_OPERATOR_SETUP.sh

echo "=== JAVA STATIC SECURITY SCAN ==="
/opt/enormity-build/scripts/STATIC_SECURITY_SCAN.sh
