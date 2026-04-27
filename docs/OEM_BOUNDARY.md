# OEM Boundary Policy

This file defines how Enormity works with the OEM CloudPatrol codebase.

## What We Preserve

- Existing OEM endpoint paths.
- Existing OEM PDF/Excel export behavior.
- Existing login/session behavior.
- Existing device ingestion flow.
- Existing database table names and entity models.

## What We Improve

- Input validation.
- SQL safety.
- Error handling.
- Logging consistency.
- Export regression protection.
- KPM reporting as additional Enormity endpoints.
- Operational dashboards and APIs through Enormity Nexus and the sidecar.
- Portal UI consistency through the Enormity portal theme layer.

## What We Do Not Do

- We do not remove OEM provenance.
- We do not rename OEM packages simply to obscure origin.
- We do not rewrite stable OEM code for cosmetic reasons.
- We do not replace OEM behavior without release evidence and rollback notes.

## Preferred Pattern

1. Keep OEM controller endpoint stable.
2. Validate input with Enormity validators.
3. Delegate new behavior to an Enormity-owned service/package.
4. Return OEM-compatible response shapes where the frontend expects them.
5. Add regression coverage before release.

## MySTI Positioning

The innovation is the Enormity engineering layer:

- Security hardening of a production OEM platform.
- Enormity Nexus operational API.
- KPM PDF/reporting engine.
- Sidecar API and observability.
- Database procedures/views/indexes.
- Portal UI/UX modernization.
- Release governance and regression controls.
