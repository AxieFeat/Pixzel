# Build conventions

This included build follows Arc's build structure: precompiled Kotlin convention plugins, a shared version catalog, typed project accessors and small module scripts. It imports `../gradle/libs.versions.toml` rather than maintaining a second catalog.

| Convention | Responsibility |
| --- | --- |
| `pixzel.base` | Kotlin/JVM, application JDK 25 toolchain and JUnit Platform execution |
| `pixzel.testing` | Shared JUnit API, engine and launcher dependencies |
| `pixzel.publishing` | Local Maven artifacts, source JARs, uniform coordinates and opt-in remote repositories |
| `pixzel.detekt` | Arc's Detekt configuration, optional module overrides, baselines and reports |
| `pixzel.verification` | Module/package/coordinate checks, independent layers, neutral adapter, exact Arc resolution and multiline KDoc |

The root `gradle.properties` owns the group, local layout version and Java application toolchain. Convention plugins run on Gradle's daemon JDK; no separate build-logic Java version overrides it. Root settings include all six modules normally plus this project's own build-logic only.

The `arcDependency` helper declares the selected Arc coordinates via the version-catalog aliases. Default dependency mode is exclusive Maven local for group `arc.engine`, version `1.0-layout-SNAPSHOT`. The user may select a different local Maven repository with the standard `-Dmaven.repo.local` property. No raw native dependency is declared here. The concrete demo selects public OpenGL/Vulkan providers from Arc.

All projects share `pixzel.engine` and the root-selected version, default `0.1.0-layout-SNAPSHOT`. Local `publishToMavenLocal` publishes core, common and Arc adapter without credentials. Remote repositories exist only with `publishRemote=true` and explicit remote Arc version/channel and Pixzel publication version/channel. See [the full guide](../docs/LOCAL_MAVEN_LAYOUT.md). `skipPublishing=true` skips publication setup; `skipDetekt=true` skips Detekt configuration.

The initial module baselines record existing findings when adopting Arc's rules. New findings fail check; the baseline is never regenerated automatically. HTML/XML reports are written under each module's build/reports/detekt. Use multiline KDoc including short descriptions. Archived delivery bytes are not live inputs.
