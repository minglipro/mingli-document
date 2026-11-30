plugins {
    kotlin("jvm")
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(project(":format-json"))
    implementation(project(":format-cbor"))
    implementation(project(":kotlin-module"))
    implementation("org.openjdk.jmh:jmh-core:1.37")
    annotationProcessor("org.openjdk.jmh:jmh-generator-annprocess:1.37")
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin:2.23.0")
    implementation("tools.jackson.core:jackson-databind:3.3.0")
}

tasks.withType<org.gradle.api.tasks.compile.JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}

tasks.register<JavaExec>("jmh") {
    group = "benchmark"
    description = "Runs JMH benchmarks."
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("org.openjdk.jmh.Main")
    javaLauncher.set(javaToolchains.launcherFor {
        languageVersion.set(JavaLanguageVersion.of(17))
    })
    val configuredArgs = (project.findProperty("jmhArgs") as String?)
        ?.trim()
        ?.split(Regex("\\s+"))
        ?.filter { it.isNotEmpty() }
    args = configuredArgs ?: listOf("-rf", "text", "-wi", "3", "-i", "5", "-f", "1")
}