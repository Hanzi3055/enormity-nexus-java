#!/usr/bin/env bash
set -u

BASE_URL="${BASE_URL:-http://127.0.0.1:5050}"
OUT_DIR="${OUT_DIR:-/tmp/enormity-oem-auth-export-checks}"
COOKIE_HEADER="${COOKIE_HEADER:-}"
QUERY_STRING="${QUERY_STRING:-}"
FAILURES=0

mkdir -p "$OUT_DIR"

if [ -z "$COOKIE_HEADER" ]; then
  echo "COOKIE_HEADER is required. Example:"
  echo "COOKIE_HEADER='JSESSIONID=...' QUERY_STRING='BeginTime=2026-04-01&EndTime=2026-04-25' $0"
  exit 2
fi

echo "=== AUTHENTICATED OEM EXPORTS ==="
for endpoint in \
  "/pdf/exportTableForHistory" \
  "/pdf/exportTableForSummReport" \
  "/pdf/exportTableForDetailReport" \
  "/export/exportTableForHistory" \
  "/export/exportTableForSummReport" \
  "/export/workTimeAttendance"; do
  safe_name="$(echo "$endpoint" | tr '/?' '__')"
  out_file="$OUT_DIR/${safe_name}.bin"
  url="$BASE_URL/api$endpoint"
  if [ -n "$QUERY_STRING" ]; then
    url="$url?$QUERY_STRING"
  fi
  status="$(curl -s -b "$COOKIE_HEADER" -o "$out_file" -w '%{http_code}' "$url")"
  size="$(wc -c < "$out_file" 2>/dev/null || echo 0)"
  type="$(file -b "$out_file" 2>/dev/null || echo unknown)"
  echo "$status size=$size type=$type $endpoint"
  if [ "$status" != "200" ]; then
    echo "FAIL: $endpoint returned HTTP $status"
    FAILURES=$((FAILURES + 1))
  elif [ "$size" -lt 100 ]; then
    echo "FAIL: $endpoint returned too-small payload: $size bytes"
    FAILURES=$((FAILURES + 1))
  fi
done

if [ "$FAILURES" -eq 0 ]; then
  echo "Authenticated OEM export regression checks passed."
  exit 0
fi

echo "Authenticated OEM export regression checks failed: $FAILURES failure(s)."
exit 1
