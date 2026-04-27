# Enormity CloudPatrol Risk Register

This register tracks operational risks introduced by improving the OEM
CloudPatrol platform. It is intended for production governance and MySTI
evidence.

| ID | Risk | Layer | Likelihood | Impact | Mitigation | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| R-001 | OEM PDF/Excel export format changes break existing customers | Java/OEM | Medium | High | Keep OEM endpoints unchanged; regression test exports before release | Enormity |
| R-002 | Raw request parameter parsing causes `500` errors or injection paths | Java/OEM | Medium | High | Replace raw parsing with `PatrolRequestValidator`; run static scan | Enormity |
| R-003 | Operator Setup endpoints fail because Spring path variables are compiled without parameter metadata | Java/OEM | Low | High | Use explicit `@PathVariable("name")`; run operator regression | Enormity |
| R-004 | Portal UI CSS patches conflict and create unreadable dark/light mode | Frontend/OEM | Medium | Medium | Use one final portal design-system layer; avoid chunk-level one-off patches | Enormity |
| R-005 | Sidecar downtime blocks Enormity dashboards and KPM reports | Sidecar | Medium | Medium | PM2 ecosystem, smoke test, health endpoint, graceful restart | Enormity |
| R-006 | Database query performance degrades as patrol history grows | Database | Medium | High | Composite indexes on `historydatas`, `alarmdatas`, and report views | Enormity |
| R-007 | MySQL/Redis exposed externally | Infrastructure | Low | High | Firewall rules, nginx proxy only, periodic port audit | Enormity |
| R-008 | Audit log grows without bounds | Database/Sidecar | Medium | Medium | Daily cleanup job for rows older than 90 days | Enormity |
| R-009 | Secrets accidentally enter public repos or Docker image context | DevOps | Medium | High | `.dockerignore`, no `.env` commits, review `git status --short` | Enormity |
| R-010 | Landing site changes are confused with production portal changes | Process | Medium | Medium | Maintain explicit landing/software boundary in docs and commits | Enormity |
| R-011 | NGINX config reload breaks portal or sidecar routing | Infrastructure | Low | High | Always run `nginx -t`; keep backups of server blocks | Enormity |
| R-012 | New Enormity endpoints create inconsistent response contracts | Sidecar | Medium | Medium | Standardize `{ success, data, timestamp }`; smoke test core endpoints | Enormity |
| R-013 | Unsupported OEM code changes complicate future vendor upgrades | Java/OEM | Medium | Medium | Document every patch in `SECURITY_FIXES.md` and `CHANGELOG_ENORMITY.md` | Enormity |
| R-014 | Users reject UI due to poor contrast or slow theme switching | Frontend/OEM | Medium | Medium | WCAG contrast, immediate theme class, reduced CSS conflicts | Enormity |
| R-015 | Manual deployment steps create inconsistent production state | DevOps | Medium | High | Use compile/smoke scripts and release checklist | Enormity |

## Current Highest Priority

1. Keep OEM exports stable.
2. Keep Operator Setup stable.
3. Continue Java parameter validation hardening.
4. Reduce portal CSS drift.
5. Maintain sidecar health and observability.

## Review Cadence

Review this file after every production sprint or after any incident involving:

- Java controller behavior.
- PDF/Excel exports.
- Login/auth/session behavior.
- Database performance.
- Portal UI theme regressions.
- Sidecar API availability.
