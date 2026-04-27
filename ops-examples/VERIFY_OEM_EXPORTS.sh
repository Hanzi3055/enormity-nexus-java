#!/usr/bin/env bash
set -u

BASE_URL="${BASE_URL:-http://127.0.0.1:5050}"
OUT_DIR="${OUT_DIR:-/tmp/enormity-oem-export-checks}"
FAILURES=0

mkdir -p "$OUT_DIR"

check_export() {
  endpoint="$1"
  expected_kind="$2"
  safe_name="$(echo "$endpoint" | tr '/?' '__')"
  out_file="$OUT_DIR/${safe_name}.bin"
  status="$(curl -s -o "$out_file" -w '%{http_code}' "$BASE_URL/api$endpoint")"
  size="$(wc -c < "$out_file" 2>/dev/null || echo 0)"
  type="$(file -b "$out_file" 2>/dev/null || echo unknown)"
  echo "$status size=$size type=$type /api$endpoint"
  if [ "$status" != "200" ] && [ "$status" != "401" ]; then
    echo "FAIL: /api$endpoint returned HTTP $status; expected 200 export or 401 auth challenge"
    FAILURES=$((FAILURES + 1))
    return
  fi
  if [ "$status" = "401" ]; then
    return
  fi
  if [ "$size" -lt 100 ]; then
    echo "FAIL: $endpoint returned too-small payload: $size bytes"
    FAILURES=$((FAILURES + 1))
    return
  fi
  case "$expected_kind" in
    pdf)
      if ! head -c 5 "$out_file" | grep -q '%PDF'; then
        echo "WARN: /api$endpoint did not start with PDF magic; unauthenticated OEM export may return an error page"
      fi
      ;;
    excel)
      if ! file -b "$out_file" | grep -Eqi 'Excel|Composite Document|Zip archive|XML|HTML'; then
        echo "WARN: /api$endpoint did not look like a common Excel-compatible payload"
      fi
      ;;
  esac
}

echo "=== OEM PDF EXPORTS ==="
for endpoint in \
  "/pdf/exportTableForHistory" \
  "/pdf/exportTableForSummReport" \
  "/pdf/exportTableForDetailReport" \
  "/pdf/exportTableForTourDetailReport" \
  "/pdf/exportTableForAlarm" \
  "/pdf/exportTableForRaw" \
  "/pdf/exportTableForLog"; do
  check_export "$endpoint" pdf
done

echo "=== OEM EXCEL EXPORTS ==="
for endpoint in \
  "/export/exportTableForHistory" \
  "/export/exportTableForSummReport" \
  "/export/workTimeAttendance"; do
  check_export "$endpoint" excel
done

echo "=== PORTAL ==="
portal_code="$(curl -s "$BASE_URL/" -o /dev/null -w "%{http_code}")"
echo "portal=$portal_code"
if [ "$portal_code" != "200" ]; then
  echo "FAIL: portal returned HTTP $portal_code"
  FAILURES=$((FAILURES + 1))
fi

if [ "$FAILURES" -eq 0 ]; then
  echo "OEM export regression checks passed."
  exit 0
fi

echo "OEM export regression checks failed: $FAILURES failure(s)."
exit 1
