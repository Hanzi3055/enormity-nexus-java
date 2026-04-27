#!/usr/bin/env bash
set -u

if [ -z "${SRC_ROOT:-}" ]; then
  if [ -d "src/com/tour/controller" ]; then
    SRC_ROOT="src/com/tour/controller"
  else
    SRC_ROOT="/opt/enormity-build/src/com/tour/controller"
  fi
fi
FAIL_ON_FINDINGS="${FAIL_ON_FINDINGS:-0}"
FINDINGS=0

scan() {
  label="$1"
  pattern="$2"
  echo "=== $label ==="
  output="$(grep -rnE "$pattern" "$SRC_ROOT" 2>/dev/null | grep -v '\.bak' | grep -v 'INSERT " + table' || true)"
  if [ -n "$output" ]; then
    echo "$output"
    count="$(printf '%s\n' "$output" | wc -l)"
    FINDINGS=$((FINDINGS + count))
    echo "count=$count"
  else
    echo "none"
  fi
}

scan_info() {
  label="$1"
  pattern="$2"
  echo "=== $label ==="
  output="$(grep -rnE "$pattern" "$SRC_ROOT" 2>/dev/null | grep -v '\.bak' || true)"
  if [ -n "$output" ]; then
    echo "$output"
    count="$(printf '%s\n' "$output" | wc -l)"
    echo "count=$count"
  else
    echo "none"
  fi
}

echo "Static security scan root: $SRC_ROOT"

scan "Raw request parseInt hotspots" 'Integer\.parseInt\(request\.getParameter'
scan "Raw request file path hotspots" 'new File\(.*request|getParameter\(.*path|getParameter\(.*file'
scan "printStackTrace in controllers" 'printStackTrace\('
scan "System.out/System.err in controllers" 'System\.(out|err)\.println'
scan "Raw Statement usage in controllers" 'createStatement\(|(^|[^A-Za-z])Statement[[:space:]]+[A-Za-z_]'
scan "String SQL concatenation hints" 'SELECT .*"\s*\+|UPDATE .*"\s*\+|DELETE .*"\s*\+|INSERT .*"\s*\+'
scan_info "Limit/pageSize handling locations" 'getParameter\("limit"\)|getParameter\("pageSize"\)'

echo "=== SUMMARY ==="
echo "findings=$FINDINGS"

if [ "$FAIL_ON_FINDINGS" = "1" ] && [ "$FINDINGS" -gt 0 ]; then
  exit 1
fi

exit 0
