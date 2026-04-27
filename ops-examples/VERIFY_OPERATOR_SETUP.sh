#!/usr/bin/env bash
set -u

BASE_URL="${BASE_URL:-http://127.0.0.1:5050}"
FAILURES=0

check_endpoint() {
  path="$1"
  expected_note="$2"
  out="/tmp/operator-setup-$(echo "$path" | tr '/?' '__').txt"
  status="$(curl -s -o "$out" -w '%{http_code}' "$BASE_URL$path")"
  if [ -f "$out" ]; then
    size="$(wc -c "$out" 2>/dev/null | awk '{print $1}')"
    first="$(head -c 120 "$out" 2>/dev/null | tr '\n' ' ')"
  else
    size=0
    first=""
  fi
  echo "$status size=$size $path -- $expected_note"
  if [ "$status" = "500" ]; then
    echo "FAIL: $path returned 500"
    echo "$first"
    FAILURES=$((FAILURES + 1))
  fi
  if grep -qi 'Orz' "$out" 2>/dev/null; then
    echo "FAIL: $path returned OEM generic Orz failure"
    echo "$first"
    FAILURES=$((FAILURES + 1))
  fi
}

echo "=== OPERATOR SETUP REGRESSION ==="
check_endpoint "/api/user/deptUnAdmin/1" "should challenge auth or return data, not 500"
check_endpoint "/api/user/userUnAdmin/1" "should challenge auth or return data, not 500"
check_endpoint "/api/dept/list" "setup list should not 500"
check_endpoint "/api/role/list" "setup list should not 500"

portal_code="$(curl -s "$BASE_URL/" -o /dev/null -w '%{http_code}')"
echo "portal=$portal_code"
if [ "$portal_code" != "200" ]; then
  echo "FAIL: portal returned $portal_code"
  FAILURES=$((FAILURES + 1))
fi

if [ "$FAILURES" -eq 0 ]; then
  echo "Operator setup regression checks passed."
  exit 0
fi

echo "Operator setup regression checks failed: $FAILURES failure(s)."
exit 1
