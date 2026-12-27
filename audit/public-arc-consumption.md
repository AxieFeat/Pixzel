# Enforce public Arc consumption

## Changes and rationale

The old source check covered a few imports in three modules. It could not distinguish a real
desktop bootstrap from exported driver identity, and it did not inspect resolved paths or JVM
signatures. The root check now classifies all six modules and their main/test source sets. The
source scan uses configured Kotlin/Java inputs; repository history under `docs/delivery` is not
a consumer. Build declarations are checked separately.

The compiler gate identifies classes owned by the selected backend JARs, even if a class has a
neutral package name. ASM reads actual class-file structures, including generic signatures and
record components. Only an immediate singleton → neutral configuration call, or the documented
font factory, is removed from an analysis copy. Neutral casts and forward jumps can preserve
the argument of the real desktop demo's conditional selection. Storage, returns and other calls
do not qualify. Plain prose is not treated as an executable reference. ASM belongs only to the
included build. Removed the unused direct LWJGL version aliases and native classifier helper
after checking active Gradle declarations for callers.

Runtime ownership is path- and variant-specific. For Arc `9507184-optimization`, inspected the
ten cached `desktopApiElements-published`/`desktopRuntimeElements-published` module descriptors:
core and annotation contracts introduce no LWJGL binding on the compile path. Actual runtime
owners include `arc-common` (core/STB), GLFW, OpenGL, Vulkan (Vulkan/shaderc/VMA) and native
fonts (core/FreeType/HarfBuzz). A binding can depend on the LWJGL core library. The separate
OSHI → JNA/JNA Platform JPMS route starts at `arc-common` and matches the cached Maven POMs.
The same shared node reached from an independent dependency has no such permission. An unrelated
Arc module or unknown binding is not an implicit runtime owner.

## Verification performed locally

JDK 21, Kotlin compiler 2.4.10, Gradle API 9.6.1 and ASM 9.9. Direct compiler and test
processes used `-XX:ActiveProcessorCount=1 -Xmx384m -XX:+UseSerialGC`. These were headless checks:

- Compiled the complete new verifier and test support with `K2JVMCompiler -jvm-target 21` and the
  Kotlin SAM-with-receiver plugin for `org.gradle.api.HasImplicitReceiver` against the local Gradle
  and Kotlin plugin APIs. Recompiled the same sources independently with the 2.3.21 Kotlin
  compiler and SAM plugin bundled with Gradle 9.6.1; the same fixtures and 137-source pass succeeded.
- Ran `pixzel.verification.BoundaryPolicyChecks .`. The harness compiles 28 small Java sources
  (fixtures and public-interface stand-ins) with `javac --release 21 -proc:none -g`. Checks cover
  invocation owners, generic-only and array types, reflective names, permitted prose, record
  signatures, direct selectors, fields, returns, storage and the wrong callee. Runtime path
  controls include a legal binding/OSHI route and shared, direct, neutral-owner and wrong-edge
  negatives. Local neutral-name JAR controls contain genuine class bytes, including generic-only
  raw references. The extra source pass checked **105 main and 32 test files** in the default
  language roots of this checkout. Archived overlays were not counted.
- Compiled the unchanged `ArcDemo.kt`, `ArcDemoCapture.kt` and `HealthBar.kt` against the pinned
  published Arc and Pixzel libraries. Ran `CompiledConsumerChecks demo` with the fresh classes
  and four actual backend JARs: **11 classes passed against 228 backend class names**.
- Compiled three Kotlin controls against the same Arc pin and ran `CompiledConsumerChecks
  bootstrap-controls`. Immediate conditional selection passed; storing and returning the selected
  driver both reported **both** concrete types as forbidden.

- Ran Detekt CLI 1.23.8 on all added verifier, test-support and Kotlin fixture sources with
  `--config config/detekt.yml --build-upon-default-config` and **no baseline for these files**.
  After simplifying two functions and fixing package/formatting issues, the run exited 0.
  This was a targeted, non-type-resolved source run, not Detekt for every module.

For reproducible direct runs, `POLICY_CP` denotes the freshly compiled verifier/test classes
plus their Kotlin/Gradle/ASM classpath; `DEMO` and `CONTROLS` are the two fresh Kotlin output
directories. `GLFW_JAR`, `GL_JAR`, `VK_JAR` and `FONT_JAR` are the four
`9507184-optimization` desktop backend artifacts. The test entry points actually invoked were:

```sh
java -XX:ActiveProcessorCount=1 -Xmx384m -XX:+UseSerialGC -cp "$POLICY_CP" pixzel.verification.BoundaryPolicyChecks .
java -XX:ActiveProcessorCount=1 -Xmx384m -XX:+UseSerialGC -cp "$POLICY_CP" pixzel.verification.CompiledConsumerChecks \
  demo "$DEMO" "$GLFW_JAR" "$GL_JAR" "$VK_JAR" "$FONT_JAR"
java -XX:ActiveProcessorCount=1 -Xmx384m -XX:+UseSerialGC -cp "$POLICY_CP" pixzel.verification.CompiledConsumerChecks \
  bootstrap-controls "$CONTROLS"
```

The local checks did **not** execute the Gradle lifecycle, resolve every consumer graph through
Gradle, launch a window, or run the native/font/GPU suites. The relevant integration entry point
is `./gradlew verifyBoundaries`. These results do not certify rendered output or dynamic reflection.
