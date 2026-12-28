# Local Maven layout, toolchain and Arc integration qualification

Qualified source: `9b2a95662e3d4f194c118c55f09caadb83febd0a`.
The actual Windows-host qualification was completed on 2026-12-28 UTC.
This is an independent read-only review of the test XML, raw invocation
logs, artifact metadata and physical bytes from that run, not another
build of this audit-only commit.

## Preserve and explain the actual failures

| Attempt and source | Observed failure | Correction |
|---|---|---|
| 01, `e7d7b2f3687f1eeb53d2d6d17eaaaa8262618f7e` | `:pixzel-core:detekt` rejected JVM target 25; the Detekt analysis compiler accepted targets through 22. | Explicit Detekt analysis target 21 in `79c33f1a0736432aaa7486a289d466a0774bf65c`, distinct from the application toolchain. |
| 02, `79c33f1a0736432aaa7486a289d466a0774bf65c` | Even with the analysis target corrected, the Java 25 daemon invocation failed at the same Detekt task with the raw message `25.0.5.1`. | Run the actual Gradle/Detekt daemon on Oracle JDK 21. Preserve exact Java 25 for Kotlin compilation and tests. Do not infer a deeper exception than the retained log establishes. |
| 03, `79c33f1a0736432aaa7486a289d466a0774bf65c` | The standalone check passed, but `:verifyArcResolution` failed before checking dependencies: the task extension container had no `VersionCatalogsExtension`. | Capture the catalog from the owning project before task registration in `9b2a95662e3d4f194c118c55f09caadb83febd0a`; retain the actual version, identity and classpath checks. |

The three exit-1 logs were independently rehashed and retained. These
are real failures, not discarded observations. The final successful
invocations used Gradle 9.9.4 on Oracle JDK 21.0.10+8-LTS-217 and exact
Eclipse Temurin JDK 25.0.5.1+2-LTS for compilation and test execution.
Toolchain auto-detection and auto-download were disabled. This fixes
the analysis boundary without downgrading application bytecode,
disabling Detekt or changing project dependencies.

## Executed on the qualified source

The actual project graph contained only the project's own `:build-logic`
included build and six modules: `pixzel-core`, `pixzel-common`,
`pixzel-arc`, `pixzel-test`, `pixzel-samples` and `pixzel-demo`.
The source preflight confirmed 135 Kotlin sources and 31 JUnit-bearing
files; all ten source control tests passed.

| Check | Result |
|---|---|
| Standalone `verifyLayout`, `verifyBoundaries`, `verifyCodeStyle` and core/common/test/samples `check` | Passed, including actual Detekt tasks. |
| Standalone JVM tests | Common 115, test 2, samples 1; total 118, zero skips or failures. Core had no test sources. |
| Arc integration `verifyArcResolution`, Arc and demo `build`, independent resolved-byte observation | Passed; actual Detekt tasks ran for both Arc and demo. |
| Arc integration tests | Nine passed: seven real font layout/rasterization tests and two tessellation tests; no skips. |
| Local publication | Three selected `publishToMavenLocal` tasks, all successful; no remote publication task ran. |

The independent review parsed all 31 retained XML suites, totaling 127
tests, zero failures, zero errors and zero skips. The seven font tests
exercise real Latin/Cyrillic and mixed bidirectional text, fallback and
ligatures, glyph-density rasterization, font revisions, real bold
variants, styled spans and grapheme-safe wrapping. The two tessellation
tests cover a supported intersecting path and a bounded rejection of
dense crossings. These are not a live GUI or framebuffer observation.

## Actual Arc binary provenance

All resolved Arc artifacts were the already qualified
`arc.engine:…:1.0-layout-SNAPSHOT` physical desktop payloads from Arc
source `5c73abadaff628fadf57649931d63ef58e2b8b31`
(receipt SHA-256 `06dd5c9e440d0367ebade820516beac8ee7a694ec2aab286a2806e634943f68a`).
The observer checked the actual artifact identities and bytes, not a
substituted source project or a version string alone.

| Module | Compile | Runtime | Test compile | Test runtime |
|---|---:|---:|---:|---:|
| `pixzel-arc` | 4 | 0 | 4 | 4 |
| `pixzel-demo` | 10 | 10 | 10 | 10 |

All 52 artifact-lane observations were independently rehashed with
zero mismatches. The empty `pixzel-arc` ordinary runtime Arc lane is
intentional: the adapter's Arc dependencies are compile-only, and its
consumer supplies the backend/runtime. The demo has an actual
Arc runtime closure. No cross-repository composite substitution was
observed.

## Actual local publications

Group `pixzel.engine`, version `0.1.0-layout-SNAPSHOT`.

| Artifact | Classes in the JVM JAR |
|---|---:|
| `pixzel-core` | 292 |
| `pixzel-common` | 175 |
| `pixzel-arc` | 60 |

All 18 physical publication files were independently rehashed with no
mismatch. Direct POM and Gradle module inspection confirmed all three
actual coordinates, API/runtime/source variants and all nine referenced
payload entries (sizes and SHA-256 values). Common and Arc adapter
publish dependencies on the exact core coordinate; neither the POM nor
the normal published runtime variant embeds Arc as a dependency.
Demo, samples and test roles were not published. All 287 previously
staged Maven artifact rows remained byte-identical.

## Evidence identifiers

The retained evidence contains the machine-specific invocation details;
this audit includes only its relative identifiers and checksums.

| Evidence | SHA-256 |
|---|---|
| `qualification.json` | `0fd67042269450ab568c71ef87fbc3e3c6f0a8b19d9c07b98035de1b80b58062` |
| `01-projects.log` | `898ad5116bde5da8f8260ad990508f1141fd5a4c388adf73db529fd08232fb21` |
| `02-tasks.log` | `e09c1d7eb75a8d5368710ef89978889d55d62c24658111c7157123e7a05af7be` |
| `03-toolchains.log` | `36ceacc36be1990c004a90910b1766b865de0216a901909c02ceb40cc33ec807` |
| `04-standalone-check.log` | `0c45f1a815203b4a58a3ce8af03055341d8ad69dfbb175accbc2319dd93b3f71` |
| `05-arc-integration.log` | `ae1a994860bedfc81fa190746aa962a2a8f04eae2f242db3dbb0a008a73d2444` |
| `06-local-publish.log` | `984f1f27c702cb4559e3f3292cef3dd9bf68f791619b0308ab8aa14bae1c6d4b` |
| `source-controls.log` | `7dda6fd70beccfdf92aecc5a3d235bf51bad5b90186dfdf8a5502d738eac76e4` |
| `source-preflight.log` | `1e8f6385001ffb1a89c2183905fad9d63611a81558f4ebea5353dd4a0d55472b` |
| Attempt 01 `03-standalone-check.log` | `cf05db646bf521f4827cd8d3e7476504b0d0179435e63803ca1f5233fa5a9ef2` |
| Attempt 02 `03-standalone-check.log` | `c1ad7b0c35c3f4e442a51d7805a397f966bb80d1e880364cb538e5e1941cc5c5` |
| Attempt 03 `05-arc-integration.log` | `f8633bae2982079966b04d600f7a9b5aab11c813989dcaa952c9c88afcb3dae5` |

The audit independently compared the lengths and SHA-256 values of
all 50 receipt evidence files, plus the receipt's own final digest.

## Limitations

This qualifies the exact observed local Maven publication and its
actual JVM/Arc tests, not a live graphics GUI, a GPU frame, cross-platform
execution, remote publication, deployment, or a global Maven repository.
Gradle emitted Gradle 10 compatibility warnings; these are not fixed or
waived here. The mutable SNAPSHOT coordinate must be rechecked after any
later publication. The genuine consumer must provide the appropriate
Arc runtime and run its own UI/graphics validation.

No production source, build configuration, test, generated artifact,
toolchain setting or publication action was changed by this audit.
