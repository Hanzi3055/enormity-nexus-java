# Enormity CloudPatrol Release Checklist

This checklist is the required release gate for Enormity changes applied to the
OEM CloudPatrol system. It separates operational safety from feature delivery so
MySTI reviewers can see that Enormity enhancements are controlled, testable, and
reversible.

## Scope Boundary

- OEM application: CloudPatrol Java/Tomcat portal on `127.0.0.1:5050`.
- Enormity Java patches: `/opt/enormity-build/src`.
- Enormity sidecar: `/opt/enormity-sidecar` on `127.0.0.1:3100`.
- Portal UI injection: `/opt/CloudPatrol/appFile/web/ROOT/WEB-INF/classes/static`.
- Public marketing site is out of scope for this checklist.

## Pre-Release Checks

1. Confirm working tree status in all repos:
   ```bash
   cd /opt/enormity-build && git status --short
   cd /opt/enormity-sidecar && git status --short
   cd /var/www/enormity_next && git status --short
   ```

2. Confirm the portal and sidecar are reachable:
   ```bash
   curl -s http://127.0.0.1:5050/ -o /dev/null -w 'portal=%{http_code}\n'
   curl -s http://127.0.0.1:3100/api/enormity/health
   ```

3. Run Java static security scan:
   ```bash
   /opt/enormity-build/scripts/STATIC_SECURITY_SCAN.sh
   ```

4. Run OEM export regression:
   ```bash
   /opt/enormity-build/VERIFY_OEM_EXPORTS.sh
   ```

5. Run operator setup regression:
   ```bash
   /opt/enormity-build/scripts/VERIFY_OPERATOR_SETUP.sh
   ```

6. Run Enormity sidecar smoke test:
   ```bash
   /opt/enormity-sidecar/scripts/smoke-test.sh
   ```

## Build And Restart

Use the reproducible compile script instead of manual `javac` commands:

```bash
/opt/enormity-build/scripts/compile.sh
```

Restart sidecar only when sidecar files changed:

```bash
/usr/local/bin/pm2 restart enormity-sidecar
```

Validate nginx before reload:

```bash
nginx -t && nginx -s reload
```

## Post-Release Smoke Tests

```bash
/opt/enormity-build/RUN_REGRESSION_CHECKS.sh
```

Expected minimum result:

- Portal returns `200`.
- Sidecar health returns JSON or an explicit non-200 status that is documented.
- OEM PDF/Excel endpoints return `200` or `401` when unauthenticated, never `500`.
- Operator Setup endpoints return `401` without token, not `500` or `Orz`.
- `nginx -t` succeeds.

## Rollback Notes

- Java rollback: restore previous `.class` files or redeploy from the OEM backup.
- Portal UI rollback: restore backed up static assets under
  `/opt/CloudPatrol/appFile/web/ROOT/WEB-INF/classes/static`.
- Sidecar rollback: use `git log --oneline`, checkout the prior commit, then
  `pm2 restart enormity-sidecar`.
- Database rollback: schema changes require explicit reverse SQL; do not drop
  indexes or procedures during an incident unless the root cause is confirmed.

## Release Evidence To Save

Save command output for:

- `git log --oneline -3` for each repo.
- `RUN_REGRESSION_CHECKS.sh`.
- `STATIC_SECURITY_SCAN.sh`.
- `VERIFY_OEM_EXPORTS.sh`.
- `VERIFY_OPERATOR_SETUP.sh`.
- `pm2 list`.
- `nginx -t`.
