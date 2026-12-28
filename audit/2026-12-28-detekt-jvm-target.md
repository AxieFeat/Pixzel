# Separate Detekt analysis target from the application toolchain

## Verified failure

The independent QA owner configured the exact previous Pixzel checkpoint
`e7d7b2f3687f1eeb53d2d6d17eaaaa8262618f7e`. Gradle compiled the convention build and passed
`verifyLayout`, `verifyBoundaries`, and `verifyCodeStyle`, then stopped at `:pixzel-core:detekt`:

> Invalid value (25) passed to --jvm-target, must be one of [1.6, 1.8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22]

The preserved local evidence is `Pixzel-project-layout-qualification-01/03-standalone-check.log`,
SHA-256 `cf05db646bf521f4827cd8d3e7476504b0d0179435e63803ca1f5233fa5a9ef2`.
The actual cached Detekt 1.23.8 convention source `SharedTasks.kt` sets its default analysis target
from the Java project toolchain, independently of the Gradle daemon's current JDK. Pixzel requires the
JDK 25 application toolchain to consume Arc's desktop JVM 25 bytecode.

## Correction

Configure every Detekt analysis task with `jvmTarget = "21"`, matching the Arc convention at
`5c73abadaff628fadf57649931d63ef58e2b8b31`. Keep the existing Detekt plugin, reports, baseline
and named analysis task, and keep the application compiler/test execution toolchain at JDK 25.
Do not downgrade compiled Pixzel targets, change library versions, change the Gradle wrapper, skip analysis,
or modify the checked-in source or API. This is a tooling target correction, not a bytecode compatibility change.

## Verification

The source guard now requires the explicit all-Detekt-task clamp and unchanged application toolchain selection.
Negative mutation checks reject reverting Detekt to target 25 or downgrading the application to JDK 21.
The previous local layout and explicit publication boundary guards remain intact. On this checkpoint, the
static layout guard (6 modules, 3 publication roles, 135 Kotlin sources, 31 JUnit-bearing files), all seven
Python guard tests, all five Node publication-coordinate tests, and git diff --check passed. The source-only repair lane
does not rerun Gradle, native code, publication, workflow or Git push. Independent QA must rerun the real
standalone checks and renderer integration on the sealed checkpoint before it is called qualified.
