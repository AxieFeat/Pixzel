plugins {
    id("pixzel.publishing")
    id("pixzel.testing")
    id("pixzel.detekt")
}

dependencies {
    api(projects.pixzelCore)

    compileOnly(libs.arc.core)
    compileOnly(libs.arc.input.core)
    compileOnly(libs.arc.font.core)

    testImplementation(libs.arc.font.native)
}
