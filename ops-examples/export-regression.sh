#!/usr/bin/env bash
set -euo pipefail

# OEM CloudPatrol export flows use the authenticated /api/export/* and /api/pdf/*
# routes, not the bare /export/* and /pdf/* controller paths.
#
# Expected query examples:
#   HISTORY_PDF_QUERY='DeptID=1&SiteID=2&GuardID=3&Readercode=R001&BeginTime=2026-04-01%2000:00:00&EndTime=2026-04-02%2000:00:00&ExitEvent=false'
#   ATTENDANCE_XLSX_QUERY='deptId=1&dataTime=2026-04'
#
# Supply COOKIE_HEADER or OEM TOKEN_HEADER from a valid portal session to run end-to-end.

BASE_URL="${BASE_URL:-http://127.0.0.1:5050}"
WORK_DIR="${WORK_DIR:-/tmp/export-regression}"
HISTORY_PDF_QUERY="${HISTORY_PDF_QUERY:-}"
ATTENDANCE_XLSX_QUERY="${ATTENDANCE_XLSX_QUERY:-}"
COOKIE_HEADER="${COOKIE_HEADER:-}"
AUTH_HEADER="${AUTH_HEADER:-}"
TOKEN_HEADER="${TOKEN_HEADER:-}"

usage() {
  cat <<'EOF'
Usage:
  TOKEN_HEADER='<oem token>' \
  HISTORY_PDF_QUERY='DeptID=56&BeginTime=2026-04-26%2000:00:00&EndTime=2026-04-27%2000:00:00&ExitEvent=false' \
  ATTENDANCE_XLSX_QUERY='deptId=56&dataTime=2026-04' \
  bash /opt/enormity-build/scripts/export-regression.sh

Auth:
  Provide one of COOKIE_HEADER, AUTH_HEADER, or TOKEN_HEADER.

Notes:
  - HISTORY_PDF_QUERY is required.
  - ATTENDANCE_XLSX_QUERY may be supplied directly as deptId/dataTime.
  - If ATTENDANCE_XLSX_QUERY is omitted but HISTORY_PDF_QUERY contains
    DeptID and BeginTime, the attendance query will be derived automatically.
EOF
}

query_value() {
  local query="$1"
  local key="$2"
  python3 - "$query" "$key" <<'PY'
import sys
from urllib.parse import parse_qs
query, key = sys.argv[1], sys.argv[2]
vals = parse_qs(query, keep_blank_values=True).get(key, [])
print(vals[0] if vals else '')
PY
}

normalize_attendance_query() {
  local query="$1"
  local dept_id begin_time month
  dept_id="$(query_value "$query" "deptId")"
  if [[ -z "$dept_id" ]]; then
    dept_id="$(query_value "$query" "DeptID")"
  fi
  month="$(query_value "$query" "dataTime")"
  if [[ -z "$month" ]]; then
    begin_time="$(query_value "$query" "BeginTime")"
    if [[ -n "$begin_time" ]]; then
      month="${begin_time:0:7}"
    fi
  fi
  if [[ -n "$dept_id" && -n "$month" ]]; then
    printf 'deptId=%s&dataTime=%s' "$dept_id" "$month"
  fi
}

mkdir -p "$WORK_DIR"

if [[ -z "$COOKIE_HEADER" && -z "$AUTH_HEADER" && -z "$TOKEN_HEADER" ]]; then
  echo "FAIL: one auth header is required"
  usage
  exit 1
fi

if [[ -z "$HISTORY_PDF_QUERY" ]]; then
  echo "FAIL: HISTORY_PDF_QUERY is required"
  usage
  exit 1
fi

if [[ -z "$ATTENDANCE_XLSX_QUERY" ]]; then
  ATTENDANCE_XLSX_QUERY="$(normalize_attendance_query "$HISTORY_PDF_QUERY")"
fi

if [[ -z "$ATTENDANCE_XLSX_QUERY" ]]; then
  echo "FAIL: ATTENDANCE_XLSX_QUERY is required"
  echo "Hint: supply deptId/dataTime directly or provide HISTORY_PDF_QUERY with DeptID and BeginTime."
  usage
  exit 1
fi

fetch() {
  local url="$1"
  local out_prefix="$2"
  local args=(-sS -D "${out_prefix}.headers" -o "${out_prefix}.body" "$url" -w '%{http_code}')
  if [[ -n "$COOKIE_HEADER" ]]; then
    args=(-H "Cookie: ${COOKIE_HEADER}" "${args[@]}")
  fi
  if [[ -n "$AUTH_HEADER" ]]; then
    args=(-H "Authorization: ${AUTH_HEADER}" "${args[@]}")
  fi
  if [[ -n "$TOKEN_HEADER" ]]; then
    args=(-H "token: ${TOKEN_HEADER}" "${args[@]}")
  fi
  curl "${args[@]}" > "${out_prefix}.status"
}

assert_contains() {
  local file="$1"
  local pattern="$2"
  local label="$3"
  if ! grep -qi "$pattern" "$file"; then
    echo "FAIL: $label"
    echo "--- $file ---"
    cat "$file"
    exit 1
  fi
}

assert_status() {
  local file="$1"
  local expected="$2"
  local label="$3"
  local actual
  actual="$(cat "$file")"
  if [[ "$actual" != "$expected" ]]; then
    echo "FAIL: $label expected $expected got $actual"
    exit 1
  fi
}

inspect_xlsx() {
  local file="$1"
  local mode="${2:-generic}"
  python3 - "$file" <<'PY'
import io, re, sys, zipfile
path = sys.argv[1]
with zipfile.ZipFile(path) as zf:
    names = set(zf.namelist())
    if 'xl/workbook.xml' not in names:
        raise SystemExit('FAIL: workbook.xml missing')
    data = b''
    for name in names:
        if name.startswith('xl/worksheets/') or name == 'xl/sharedStrings.xml':
            data += zf.read(name)
text = data.decode('utf-8', errors='ignore')
mode = sys.argv[2] if len(sys.argv) > 2 else 'generic'
pattern_map = {
    'generic': [r'GUARD NAME', r'NAMA PK', r'保安员姓名', r'保全人員姓名', r'TARIKH', r'DATE', r'SHIFT'],
    'month_summary': [r'BULAN', r'TAHUN', r'NAMA SYARIKAT', r'ZON', r'SEKOLAH', r'Bilangan PK'],
}
patterns = pattern_map.get(mode, pattern_map['generic'])
if not any(re.search(pattern, text, re.IGNORECASE) for pattern in patterns):
    raise SystemExit('FAIL: expected attendance/history worksheet labels not found')
print('xlsx-ok')
PY
}

inspect_pdf() {
  local file="$1"
  python3 - "$file" <<'PY'
import sys
path = sys.argv[1]
data = open(path, 'rb').read()
if not data.startswith(b'%PDF'):
    raise SystemExit('FAIL: not a PDF file')
page_count = data.count(b'/Type /Page')
if page_count < 1:
    raise SystemExit('FAIL: PDF page count not detected')
print(f'pdf-ok pages={page_count}')
PY
}

join_url() {
  local base="$1"
  local suffix="$2"
  if [[ -z "$suffix" ]]; then
    printf '%s' "$base"
  elif [[ "$suffix" == \?* ]]; then
    printf '%s%s' "$base" "$suffix"
  else
    printf '%s?%s' "$base" "$suffix"
  fi
}

pdf_url="$(join_url "${BASE_URL}/api/pdf/exportTableForHistory" "$HISTORY_PDF_QUERY")"
xlsx_url="$(join_url "${BASE_URL}/api/export/workTimeAttendance" "$ATTENDANCE_XLSX_QUERY")"
month_summary_xlsx_url="$(join_url "${BASE_URL}/api/export/workTimeMonthSummaryAttendance" "$ATTENDANCE_XLSX_QUERY")"
month_summary_pdf_url="$(join_url "${BASE_URL}/api/pdf/workTimeMonthSummaryAttendance" "$ATTENDANCE_XLSX_QUERY")"

echo "Testing PDF: $pdf_url"
fetch "$pdf_url" "$WORK_DIR/history_pdf"
assert_status "$WORK_DIR/history_pdf.status" "200" "history pdf status"
assert_contains "$WORK_DIR/history_pdf.headers" "application/pdf" "history pdf content-type"
assert_contains "$WORK_DIR/history_pdf.headers" "clocking_report_pkk4\|History\|PKK" "history pdf filename"
inspect_pdf "$WORK_DIR/history_pdf.body"

echo "Testing XLSX: $xlsx_url"
fetch "$xlsx_url" "$WORK_DIR/attendance_xlsx"
assert_status "$WORK_DIR/attendance_xlsx.status" "200" "attendance xlsx status"
assert_contains "$WORK_DIR/attendance_xlsx.headers" "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet\|application/vnd.ms-excel" "attendance xlsx content-type"
assert_contains "$WORK_DIR/attendance_xlsx.headers" "guard_attendance\|Attendance\|PKK" "attendance xlsx filename"
inspect_xlsx "$WORK_DIR/attendance_xlsx.body"

echo "Testing month-summary XLSX: $month_summary_xlsx_url"
fetch "$month_summary_xlsx_url" "$WORK_DIR/attendance_month_summary_xlsx"
assert_status "$WORK_DIR/attendance_month_summary_xlsx.status" "200" "attendance month-summary xlsx status"
assert_contains "$WORK_DIR/attendance_month_summary_xlsx.headers" "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet\|application/vnd.ms-excel" "attendance month-summary xlsx content-type"
assert_contains "$WORK_DIR/attendance_month_summary_xlsx.headers" "monthly_summary\|pkk2\|AttendanceMonthSummary" "attendance month-summary xlsx filename"
inspect_xlsx "$WORK_DIR/attendance_month_summary_xlsx.body" "month_summary"

echo "Testing month-summary PDF: $month_summary_pdf_url"
fetch "$month_summary_pdf_url" "$WORK_DIR/attendance_month_summary_pdf"
assert_status "$WORK_DIR/attendance_month_summary_pdf.status" "200" "attendance month-summary pdf status"
assert_contains "$WORK_DIR/attendance_month_summary_pdf.headers" "application/pdf" "attendance month-summary pdf content-type"
assert_contains "$WORK_DIR/attendance_month_summary_pdf.headers" "monthly_summary\|pkk2\|AttendanceMonthSummary" "attendance month-summary pdf filename"
inspect_pdf "$WORK_DIR/attendance_month_summary_pdf.body"

echo "Export regression passed"
