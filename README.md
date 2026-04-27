# Enormity Java Public Layer

This repository is a public-safe extract of the Enormity-owned Java layer used
alongside the OEM CloudPatrol backend. It is intentionally not a full build of
the production system.

## What Is Included

- Enormity-owned Nexus API classes under `src/com/tour/nexus/`
- Enormity-owned API/controller glue:
  - `src/com/tour/config/NexusApiWebConfig.java`
  - `src/com/tour/controller/NexusApiController.java`
- Enormity-owned service classes under `src/com/tour/service/Enormity*.java`
- Shared Enormity validation/response helpers under `src/com/tour/util/`
- Public-safe documentation under `docs/`
- Host-specific operational script examples under `ops-examples/`

## What Is Deliberately Excluded

- OEM CloudPatrol base controllers and entities
- Bundled vendor jars from `lib/`
- Compiled `.class` files
- Live deployment snapshots and raw evidence dumps
- Host secrets, tokens, `.env` files, certificates, and private keys

## Important Context

This package is intended to show the Enormity-owned engineering layer, not to
reproduce the full OEM product. Some included Java classes reference OEM models
and services that are not redistributed here.

## Repository Layout

- `src/` - Enormity-owned Java source extract
- `docs/` - ownership, change-boundary, security, and release notes
- `ops-examples/` - example operational scripts for internal integration work

## Public Release Rule

If this repository is pushed to a public GitHub repo, keep it limited to this
curated extract. Do not merge the full `/opt/enormity-build` tree into it.
