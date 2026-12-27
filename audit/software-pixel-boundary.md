# Qualification fixes

The new full Gradle consumer gate exposed an indirect `BufferedImage` reference in two existing
`UiLifetimeTest` pixel tests. Keep the independent role strict: the unpublished software fixture now
provides `SoftwareBackend.pixelAt`, with the same packed ARGB values as before. Both pixel assertions
stay in place. AWT is still restricted to the software fixture and demo. The legacy large lifetime
test file is not structurally refactored in this narrow boundary repair.
