plugins {
    kotlin("jvm")
    id("org.jlleitschuh.gradle.ktlint")
}

kotlin {
    jvmToolchain(8)
    explicitApi()
}

dependencies {
    api(project(":contract"))
    testImplementation(kotlin("test"))
}

tasks.test {
    useJUnitPlatform()
}
