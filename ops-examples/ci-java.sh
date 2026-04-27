#!/usr/bin/env bash
set -euo pipefail

echo "=== Enormity Java CI ==="
echo "repo=/opt/enormity-build"

if [ -d /opt/enormity-build ]; then
  cd /opt/enormity-build
fi

echo "=== Static Security Scan ==="
./scripts/STATIC_SECURITY_SCAN.sh

echo "=== Source Line Count ==="
find src -name '*.java' | xargs wc -l | tail -1

echo "=== Compile Script Syntax ==="
bash -n ./scripts/compile.sh
bash -n ./scripts/export-regression.sh
bash -n ./RUN_REGRESSION_CHECKS.sh
bash -n ./VERIFY_OEM_EXPORTS.sh
bash -n ./scripts/VERIFY_OPERATOR_SETUP.sh
bash -n ./scripts/VERIFY_OEM_EXPORTS_AUTH.sh

echo "=== Evidence Files ==="
test -s OWNERSHIP.md
test -s OEM_BOUNDARY.md
test -s ENORMITY_ENGINEERING_STANDARD.md
test -s SECURITY_FIXES.md
test -s RELEASE_CHECKLIST.md
test -s RISK_REGISTER.md

echo "java-ci=passed"
