# Enormity Change Log For OEM CloudPatrol

This file documents Enormity-owned changes separately from the original OEM
CloudPatrol system. It is written for MySTI evidence and future maintainers.

## Change Boundary

Enormity changes are additive or hardening-focused unless explicitly stated.
The OEM CloudPatrol system remains the operational base. Enormity enhancements
must not silently replace OEM behavior, especially exports, login, setup pages,
or device ingestion.

## Enormity-Owned Layers

- Java security hardening under `/opt/enormity-build/src`.
- Enormity Nexus Java APIs under `NexusApiController` and services.
- Sidecar API under `/opt/enormity-sidecar`.
- KPM PDF engine under `/opt/enormity-sidecar/kpm-engine.js`.
- Database procedures, views, indexes, and Enormity tables.
- Portal UI injection assets under CloudPatrol static files.
- MySTI evidence docs and regression scripts.

## Major Change Categories

### Java Controller Hardening

- Replaced unsafe raw request parsing in selected controllers.
- Added typed validation through `PatrolRequestValidator`.
- Replaced raw exception printing with SLF4J logging.
- Preserved original OEM PDF/Excel endpoints after regression discovery.
- Fixed Spring path-variable bindings that caused Operator Setup failures.

Evidence:

- `/opt/enormity-build/SECURITY_FIXES.md`
- `/opt/enormity-build/scripts/STATIC_SECURITY_SCAN.sh`
- `/opt/enormity-build/scripts/VERIFY_OPERATOR_SETUP.sh`

### OEM Export Stability

- Restored OEM PDF export endpoint behavior.
- Kept KPM PDF exports as separate Enormity endpoints.
- Added regression scripts for unauthenticated and authenticated export checks.

Evidence:

- `/opt/enormity-build/VERIFY_OEM_EXPORTS.sh`
- `/opt/enormity-build/scripts/VERIFY_OEM_EXPORTS_AUTH.sh`

### Enormity Sidecar

- Added operational APIs for KPM reporting, patrol summaries, device status,
  alerts, audit logs, and health checks.
- Added PM2 ecosystem management and smoke testing.
- Added query timeout, graceful shutdown, health reporting, and cache safety
  improvements in previous passes.

Evidence:

- `/opt/enormity-sidecar/server.js`
- `/opt/enormity-sidecar/scripts/smoke-test.sh`
- `/opt/enormity-sidecar/README.md`

### Portal UI

- Added theme synchronization and enterprise visual override layer for the OEM
  portal.
- Current control points:
  - `/var/www/enormity_next/public/portal.css`
  - `/var/www/enormity_next/public/theme-sync.js`
  - `/opt/CloudPatrol/appFile/web/ROOT/WEB-INF/classes/static/portal.css`
  - `/opt/CloudPatrol/appFile/web/ROOT/WEB-INF/classes/static/theme-sync.js`

Policy:

- Do not append random CSS to many UMI chunk files.
- Prefer one controlled portal CSS layer.
- Keep dashboard layout placement stable unless a UX task explicitly asks for
  information architecture changes.

### Database Performance

- Added indexes for common history, alarm, audit, and Enormity lookup queries.
- Added stored procedures and views for KPM and Enormity reporting.
- Database changes must be verified with `SHOW INDEX` or `EXPLAIN`.

## Release Evidence Scripts

- `/opt/enormity-build/RUN_REGRESSION_CHECKS.sh`
- `/opt/enormity-build/VERIFY_OEM_EXPORTS.sh`
- `/opt/enormity-build/scripts/VERIFY_OPERATOR_SETUP.sh`
- `/opt/enormity-build/scripts/STATIC_SECURITY_SCAN.sh`
- `/opt/enormity-sidecar/scripts/smoke-test.sh`

## Rules For Future Changes

1. Preserve OEM behavior unless the change is explicitly documented.
2. Add regression coverage before risky fixes.
3. Keep Enormity innovation separate from OEM code in docs and commits.
4. Never commit secrets, certificates, `.env`, `.p12`, or credential JSON.
5. Verify production behavior with curl, logs, and compile output.
