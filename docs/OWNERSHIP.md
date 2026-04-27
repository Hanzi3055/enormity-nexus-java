# Enormity Java Build Ownership

This repository is the Enormity engineering layer for the OEM CloudPatrol Java
backend. It contains two clearly separated categories of code:

1. OEM-derived CloudPatrol sources used for compatibility, compilation, and
   controlled security hardening.
2. Enormity-owned enhancements, validators, APIs, release tooling, and MySTI
   evidence.

The objective is not to hide OEM provenance. The objective is to make the
Enormity contribution clear, reviewable, testable, and independently valuable.

## Enormity-Owned Areas

- `src/com/tour/enormity/`
  - Enormity ownership markers, standards, and future shared platform helpers.
- `src/com/tour/nexus/`
  - Enormity Nexus domain/API support.
- `src/com/tour/config/NexusApiWebConfig.java`
  - Enormity API web configuration.
- `src/com/tour/controller/NexusApiController.java`
  - Enormity Nexus API controller.
- `src/com/tour/service/NexusQueryService.java`
  - Enormity query service for operational dashboards and reporting.
- `src/com/tour/service/EnormityGuardQueryService.java`
  - Enormity guard analytics query service.
- `src/com/tour/util/PatrolRequestValidator.java`
  - Enormity request validation layer.
- `src/com/tour/util/ResponseBuilder.java`
  - Enormity response/error consistency helper.
- `scripts/`
  - Enormity CI, compile, regression, backup, and monitoring scripts.
- `MYSTI_EVIDENCE/`
  - MySTI evidence package.

## OEM-Controlled Areas

- Most legacy controllers under `src/com/tour/controller/`.
- ORM/entity classes under `src/com/tour/dao/`.
- Existing OEM service classes under `src/com/tour/service/`.
- OEM auth/session behavior, unless explicitly documented in
  `SECURITY_FIXES.md`.

## Engineering Rule

All future work should prefer adding Enormity-owned code in dedicated Enormity
packages and using small adapters in OEM controllers. Do not deeply rewrite OEM
controllers unless there is a security, reliability, or compatibility reason and
a regression test exists.

## Evidence Files

- `SECURITY_FIXES.md`
- `CHANGELOG_ENORMITY.md`
- `MYSTI_CHANGE_BOUNDARY.md`
- `RELEASE_CHECKLIST.md`
- `RISK_REGISTER.md`
- `PORTAL_UI_GUIDELINES.md`
- `RUN_REGRESSION_CHECKS.sh`
