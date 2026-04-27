# Public Scope

This repository is a curated public extract from the internal Enormity Java
build tree.

## Safe To Publish

- Enormity-owned Nexus API source
- Enormity-owned service/query/command classes
- Enormity-owned validation and response helpers
- Documentation that explains ownership, security hardening, and release
  governance
- Example scripts that document deployment and regression patterns

## Not Safe To Publish Here

- OEM CloudPatrol base source tree
- Third-party library jars from the internal `lib/` directory
- Raw host evidence packages and commit dumps
- Internal deployment credentials or tokens
- Customer data, runtime exports, or database snapshots

## Packaging Principle

The public repo should describe and demonstrate the Enormity-owned layer while
avoiding redistribution of the OEM base application.
