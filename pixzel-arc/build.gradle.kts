plugins {
    id("pixzel.publishing")
    id("pixzel.testing")
    id("pixzel.detekt")
}

dependencies {
    api(projects.pixzelCore)

    compileOnly(arcDependency(libs.arc.core))
    compileOnly(arcDependency(libs.arc.input.core))
    compileOnly(arcDependency(libs.arc.font.core))

    testImplementation(arcDependency(libs.arc.font.native))
}
