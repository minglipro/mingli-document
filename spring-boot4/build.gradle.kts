import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm")
    kotlin("kapt")
    id("org.jlleitschuh.gradle.ktlint")
}

kotlin {
    jvmToolchain(17)
    explicitApi()
    compilerOptions {
        // Spring Framework 7 / Spring Boot 4 基线为 JDK 17。
        jvmTarget.set(JvmTarget.JVM_17)
        // Spring Framework 7 / Boot 4 自身用较新 Kotlin 编译，适配器只消费其 Java API。
        freeCompilerArgs.add("-Xskip-metadata-version-check")
    }
}

configurations.configureEach {
    resolutionStrategy.force(
        "org.jetbrains.kotlin:kotlin-stdlib:2.0.0",
        "org.jetbrains.kotlin:kotlin-reflect:2.0.0",
    )
}

dependencies {
    compileOnly(platform("org.springframework.boot:spring-boot-dependencies:4.2.0"))
    compileOnly(project(":format-json"))
    compileOnly(project(":format-yaml"))
    compileOnly(project(":format-toml"))
    compileOnly(project(":format-csv"))
    compileOnly(project(":format-properties"))
    compileOnly(project(":format-xml"))
    compileOnly(project(":kotlin-module"))
    compileOnly("org.springframework:spring-web")
    compileOnly("org.springframework:spring-webmvc")
    compileOnly("org.springframework.boot:spring-boot-autoconfigure")
    kapt("org.springframework.boot:spring-boot-configuration-processor:4.2.0")

    api(project(":serialization"))

    testImplementation(platform("org.springframework.boot:spring-boot-dependencies:4.2.0"))
    testImplementation(project(":format-json"))
    testImplementation(project(":format-yaml"))
    testImplementation(project(":format-toml"))
    testImplementation(project(":format-csv"))
    testImplementation(project(":format-properties"))
    testImplementation(project(":format-xml"))
    testImplementation(project(":kotlin-module"))
    testImplementation("org.springframework:spring-web")
    testImplementation("org.springframework:spring-webmvc")
    testImplementation("org.springframework.boot:spring-boot-autoconfigure")
    testImplementation("org.springframework:spring-test")
    testImplementation("org.springframework.boot:spring-boot-test")
    testImplementation("org.assertj:assertj-core")
    testImplementation(kotlin("test"))
}

kapt {
    arguments {
        // 让配置处理器合并 META-INF/additional-spring-configuration-metadata.json
        arg(
            "org.springframework.boot.configurationprocessor.additionalMetadataLocations",
            layout.projectDirectory.dir("src/main/resources").asFile.absolutePath,
        )
    }
}

tasks.test {
    useJUnitPlatform()
}
