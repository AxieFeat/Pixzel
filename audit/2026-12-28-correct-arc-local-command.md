# Correct the Arc publication recipe in the Pixzel local guide

- Docs-only continuation of Pixzel 901947eceec5d6b07d737ae87e4af011add0558a. Inspected exact Arc 5c73abadaff628fadf57649931d63ef58e2b8b31 settings and docs/local-maven_ru.md. Its desktop/supported Wasm profile is selected by the explicit publishingVersion=1.0-layout-SNAPSHOT property; a bare Arc publishToMavenLocal would select the wrong or broader graph.
- Documented the exact 12 Arc publication tasks and the explicit version, including the shared optional -Dmaven.repo.local. Pixzel's own publishToMavenLocal command remains unchanged. No source, module dependency, Gradle configuration, build, artifact or remote publication changed.
