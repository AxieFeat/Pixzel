# Stock build qualification of the public Arc boundary

The last complete executable candidate was `61e8964151eb710aa3d2af1aa4ab9bdfc5b5b0db`.
The original published comparison baseline was `e04619f`. All work was in an isolated checkout.
No external package publication or window-based graphics test was performed.

## Build and verification

A real Gradle 9.6.1 wrapper/JDK 21 build used cached published Arc `9507184-optimization`, Kotlin
Gradle plugin 2.4.10, two workers, in-process compilation and a bounded daemon. The command
was equivalent to the following (the diagnostic graph task was supplied by a local init script):

```sh
./gradlew --offline --no-daemon --console=plain --max-workers=2 --no-build-cache \
  '-Dorg.gradle.jvmargs=-Xmx1280m -XX:MaxMetaspaceSize=640m -XX:ActiveProcessorCount=2 -Dfile.encoding=UTF-8' \
  -Pkotlin.compiler.execution.strategy=in-process check verifyBoundaries \
  :pixzel-common:stateChecks :pixzel-common:animationChecks
```

On the preceding functional candidate, a `--rerun-tasks` invocation with the graph diagnostic
ran all 46 actionable tasks from scratch and exited 0. After correcting the wildcard source
control and making only the verified policy/CI follow-ups, the clean executable candidate
passed the command above with the diagnostic: 48 actionable tasks, 31 executed and 17 up-to-date.
Both explicit state and animation entry points passed. No test or Detekt task was disabled.
Legacy compiler/deprecation warnings and unrelated oversized pre-existing source files remain;
this is not an assertion that the repository is universally style-clean.

| Module | Compiled main | Compiled test | JUnit tests |
| --- | ---: | ---: | ---: |
| pixzel-core | 292 | 0 | 0 |
| pixzel-common | 179 | 55 | 115 |
| pixzel-arc | 60 | 3 | 9 |
| pixzel-demo | 16 | 1 | 0 |
| pixzel-samples | 9 | 2 | 1 |
| pixzel-test | 32 | 5 | 2 |
| Total | 588 | 66 | 127 |

All 654 compiled consumer classes, the configured source gate and the included build's 31
actual javac source fixtures passed. The checkout has 138 active Kotlin/Java source files.
All 127 JUnit tests had zero failures, errors or skips. All six module Detekt tasks passed.
A separate Detekt 1.23.8 CLI run of the build-logic verifier, test support and Kotlin fixture
sources with the same project config and no new baseline also passed. The only other baseline
change in the entire feature removes five obsolete entries for the deleted range source file.

## Actual selected dependency paths

A diagnostic Gradle task inspected `ResolutionResult` for each of the 24 main/test
compile/runtime configurations. Every selected Arc coordinate was the exact pinned version,
including the root and desktop artifact variants. None of the 12 compile configurations
contained LWJGL, OSHI or JNA modules. The adapter test runtime had three Arc-owned native binding
coordinates; the demo main and test runtimes each had thirteen. All other runtime configurations
had zero of those coordinates. The stock verifier checked every selected variant and all
consumer classes; no fabricated graph or dependencies from another engine version were mixed in.

Four separate runs with an isolated local init script exercised real Gradle rejection entry
points during qualification (not just policy functions). Their expected failure reasons were:

- `verifyBoundarySources`: direct `com.github.oshi:oshi-core` runtime declaration.
- `verifyBoundarySources`: neutral local JAR containing only a genuine `sample.Generic.class`
  with `List<oshi.SystemInfo>` in its generic signature; no OSHI class in that archive.
- `verifyBoundarySources`: OSHI import in an explicitly configured Kotlin source root outside
  the default source directory.
- `verifyConsumerClasses`: `pixzel.fixture:unowned-runtime:1 [runtime] -> org.lwjgl:lwjgl:3.4.3 [runtime]`
  through a substitute local Maven fixture, despite the same LWJGL node also being reachable
  through a legitimate Arc-owned runtime path. The message names actual components and selected
  variants. No fixture dependency was added to the committed product declarations.

The pure controls additionally cover wildcard OSHI imports in every role, exact reflective
names, bare OSHI nodes without JNA, and the legal OSHI-to-JNA route. The existing public selector
syntax remained unchanged, with the direct pinned Kotlin controls described in the first audit.

## Public JVM compatibility

Compared fresh candidate JARs to the cached published e04619f JARs using ASM class names,
access flags, supertypes, interfaces, public/protected field/method descriptors, generic
signatures, constant values and declared exceptions. This structural check does not compare
method bodies, every annotation or all possible consumer semantics.

- Core: 288 public/protected JVM classes unchanged.
- Arc adapter: 37 unchanged.
- Common: 136 unchanged, with exactly four old/new name pairs due to moving the internal
  `SimpleProgress`, `SimpleRangedElement`, `SimpleSlider` and compiler-generated
  `SimpleSlider$WhenMappings` into `pixzel.component.value`. Shared class signatures were identical.

The public Kotlin contracts and component factory signatures are unchanged; accidental access
to internal JVM names is explicitly not compatible. The new packed-pixel helper lives only in
the unpublished test library, and the restored JUnit dependencies are test-only.

## Verification branch CI

Only a push to `test/public-arc-consumption` now routes to the real `check verifyBoundaries`
job and skips external publication. Existing pushes to other branches, tag events and manual
release dispatches retain their prior publication conditions. The workflow parsed with
SnakeYAML 2.0, `bash -n` accepted its command syntax, and the tracked wrapper is executable.
Both the new routing tests and existing coordinate tests passed: eight Node tests, including
mutations removing the no-publish guard or weakening the check. The checks run on the existing
JDK 21 GitHub job without package-write permission or secrets. Hosted GitHub execution is not
claimed until the workflow is actually run on GitHub.
