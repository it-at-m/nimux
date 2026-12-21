## Summary
<!-- What changed, in 1-2 sentences. -->
Closes #

## Problem and acceptance criteria
- Problem / motivation:
- Expected behavior:
- Failure cases to handle:

## Risk level
- [ ] Low  - [ ] Medium  - [ ] High (auth, payments, data, dependencies, infrastructure)
- Named human approver required:
- Required specialist reviewers:

## Scope
### Changed
-
### Intentionally out of scope / follow-ups
-

## Implementation notes
- Key design decisions or tradeoffs:
- Breaking changes / API changes:
- Firestore rules, schema, or data migration:
- Rollback plan:

## Verification
- [ ] `./gradlew test` - result:
- [ ] `./gradlew lint` - result:
- [ ] `./gradlew assembleDebug` - result:
- Negative-path / failure-case checks:
- Manual or emulator checks:
- Not verified / residual risks:

## Security and data impact
- Auth/permission changes:
- Secrets / PII / stored credentials:
- Tenant or data-isolation impact:
- Threat model / abuse cases considered:

## Human review focus
- Highest-risk files or lines:
- Assumptions reviewers must not accept without checking:
- AI-generated tests reviewed independently: [ ] yes [ ] no

## AI / agent provenance
- Agent / model / tool used:
- Human author accountable for the change:
- Plan or prompt artifact link:
- Agent self-review performed: [ ] yes [ ] no
- Independent deterministic checks run:

## UI evidence
- Screenshots / screen recordings (before and after):
- Device / Android version tested:

## Pre-merge checklist
- [ ] Diff matches the stated scope; no unrelated files or removed protections.
- [ ] Tests cover acceptance criteria and negative paths, not just happy paths.
- [ ] No new secrets, credentials, or plaintext sensitive data.
- [ ] Verification evidence was captured on the final commit.
- [ ] High-risk areas have a named human approver; author did not self-approve.
