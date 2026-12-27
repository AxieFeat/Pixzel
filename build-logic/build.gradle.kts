plugins {
    `kotlin-dsl`
    `java-gradle-plugin`
}

dependencies {
    implementation(libs.plugin.kotlin)
    implementation(libs.plugin.detekt)
    implementation(libs.asm.tree)
    implementation(libs.asm.commons)
}

kotlin {
    jvmToolchain(
        rootProject.findProperty("javaVersion").toString().toIntOrNull()
            ?: error("Java version not specified")
    )
}

val boundaryPolicyChecks = tasks.register<JavaExec>("boundaryPolicyChecks") {
    group = "verification"
    description = "Runs source, dependency-role and compiled-class boundary regression fixtures."
    dependsOn(tasks.testClasses)
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass.set("pixzel.verification.BoundaryPolicyChecks")
}

tasks.named("check") {
    dependsOn(boundaryPolicyChecks)
}
