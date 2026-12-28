# Explicit remote repository publication boundary

## Scope and inputs

This narrowly extends the local Maven layout migration at source commit
`901947eceec5d6b07d737ae87e4af011add0558a` and documentation commit
`e4743a5b880912001652f81b673f08896062876b`. Aura's independently reviewed convention
`8f89f880cab332c31dfcffce04afcd05083f08ab` demonstrates the repository selection boundary.
No graphics/UI sources, module paths, local catalog versions, local Maven routing, wrapper, dependency coordinates,
published artifact IDs, or API packages change.

## Decision and implementation

The earlier convention registered both remote repositories whenever `publishRemote=true`.
The aggregate Gradle `publish` command could consequently schedule both destinations even when only one was intended.
The handoff now requires the exact named all-publications or per-Maven-publication task for each remote destination.
At Gradle configuration, the explicitly requested task names select GitHub Packages, Reposilite, or both. Unrelated or
aggregate tasks are rejected before repositories are configured. Local publication never configures a remote destination
and requires neither credential pair. Each selected remote destination alone requires its appropriate credentials.
GitHub uses a validated owner/repository identifier and the fixed GitHub Packages host; Reposilite uses the fixed
repository host and explicit snapshots/releases channel. The historical tag/branch version and channel calculation
is preserved: its branch qualifiers need not end in a Maven SNAPSHOT suffix, but an actual SNAPSHOT is prohibited
from the releases channel.

The manual workflow retains explicit tag, branch, version, channel, Arc version, Arc channel, and authorization;
adds a target choice; and invokes only the selected named tasks. A tagged source lacking the new aggregate rejection
guard cannot use this workflow. Both checkouts no longer persist checkout credentials. The ordinary push/PR workflow
remains nonpublishing and unchanged.

## Verification and limitations

Run `python -B tools/verify_local_layout.py`, `python -B tools/test_verify_local_layout.py`, the existing
`node --test .github/scripts/publish-coordinates.test.mjs`, and `git diff --check` as source-level gates.
Negative mutation controls reject unconditional repository registration, omitted task restriction, aggregate publication,
wrong credential pair/host, incorrect dispatch, and automatic triggers. They are static checks, not Gradle configuration
or remote permission tests. On this checkpoint, the static gate passed all six modules and three publication roles
with 135 Kotlin sources and 31 JUnit-bearing files; all five negative-control tests and five existing Node tests
passed; git diff --check found no whitespace errors.

No Gradle/JVM/native build, local or external publication, workflow dispatch, network call, or Git push was performed
for this follow-up. Independent QA remains the owner of the actual local build and metadata; external publication
requires the user's separate explicit authorization and verified credentials.
