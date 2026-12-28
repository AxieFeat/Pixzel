plugins {
    application
    id("pixzel.testing")
    id("pixzel.detekt")
}
dependencies {
    implementation(projects.pixzelCommon)
    implementation(projects.pixzelTest)
    implementation(projects.pixzelSamples)
    implementation(projects.pixzelArc)

    implementation(arcDependency(libs.arc.opengl))
    implementation(arcDependency(libs.arc.glfw))
    implementation(arcDependency(libs.arc.vulkan))
    implementation(arcDependency(libs.arc.input.common))
    implementation(arcDependency(libs.arc.font.native))
}
application {
    mainClass = "pixzel.demo.ArcDemoKt"
}

// Native fixtures are executed by the JavaExec verification tasks, rather than JUnit discovery.
tasks.test {
    failOnNoDiscoveredTests = false
}

tasks.register<JavaExec>("preview") {
    group = "application"
    description = "Writes the independent software preview without opening a native window."
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass = "pixzel.demo.HeadlessDemoKt"
}

tasks.register<JavaExec>("graphicsChecks") {
    group = "verification"
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass = "pixzel.demo.ArcDemoKt"
    args("--smoke")
}

tasks.register<JavaExec>("vulkanChecks") {
    group = "verification"
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass = "pixzel.demo.ArcDemoKt"
    args("--smoke", "--vulkan")
}

tasks.register<JavaExec>("inputChecks") {
    group = "verification"
    dependsOn(tasks.testClasses)
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass = "pixzel.demo.ArcInputChecks"
}
tasks.register<JavaExec>("benchmark") {
    group = "application"
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass = "pixzel.demo.BenchmarksKt"
}
