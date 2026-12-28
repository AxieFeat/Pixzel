// Convention plugins run on Gradle's daemon JDK. Application modules select their own JDK 25 toolchain.
plugins {
    `kotlin-dsl`
    `java-gradle-plugin`
}

dependencies {
    implementation(libs.plugin.kotlin)
    implementation(libs.plugin.detekt)
}
