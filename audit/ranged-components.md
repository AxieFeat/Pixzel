# Ranged component implementation split

**Scope.** The range, slider and progress implementations previously shared one 236-line file.
They now live in separate files under the internal package `pixzel.component.value`.
The existing component factory still returns `Slider` and `Progress`. Input capture, keyboard
steps, accessible values and reduced-motion behavior use the same public contracts. Removing five
baseline entries for the deleted file does not exempt the new files from Detekt.

**Compatibility.** No source in `pixzel-core` changed. Kotlin `internal` classes can still have
public JVM names; moving `SimpleSlider`, `SimpleProgress` and `SimpleRangedElement` changes those
binary names. Java code or reflection that depended on these implementation classes must switch to
`Slider.of`, `Progress.of` or `ComponentFactory`. Do not treat this as full binary compatibility.

**Checks actually run.** With JDK 21, Kotlin 2.4.10, one active processor and a 384 MiB heap:

1. Compiled the current `DefaultComponents.kt` and three implementation files against the unchanged,
   published `pixzel-core` and `pixzel-common` at `e04619f`, using `-Xfriend-paths` for the common module.
2. Compared `javap -public -s pixzel.DefaultComponents` on the published JAR and fresh output:
   identical factory signatures. `git diff --exit-code e04619ff -- pixzel-core` also passed.
3. Compiled the repository's `SelectionValueTest` and six existing headless test-support source files.
   Invoked its six JUnit test methods against the newly emitted implementation classes first on the
   classpath. All six passed: slider range and explicit endpoints; drag, keyboard and capture loss;
   progress paint and reduced motion; checkbox/toggle; radio navigation; reentrant radio selection.

A separate source-only Detekt 1.23.8 run used `--build-upon-default-config --config config/detekt.yml`
and the existing module baseline, restricted to the three range files and `DefaultComponents.kt`.
It found a mixed-brace pointer-event branch; after fixing it the same command exited 0 with no
findings. This was not a full Gradle build, type-resolved lint of every module, GPU run, or
compatibility claim for code that imports internals.
