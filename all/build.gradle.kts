import org.gradle.jvm.tasks.Jar

plugins {
    kotlin("jvm")
    id("org.jlleitschuh.gradle.ktlint")
}

tasks.withType<Jar>().configureEach {
    archiveBaseName.set("mingli-document-all")
}

kotlin {
    // 聚合依赖包含 record-support（JDK 17+）与 jpa-hibernate，统一使用 JDK 17 工具链。
    jvmToolchain(17)
    explicitApi()
}

dependencies {
    api(project(":annotation"))
    api(project(":contract"))
    api(project(":exception"))
    api(project(":core"))
    api(project(":schema"))
    api(project(":schema-registry"))
    api(project(":validation"))
    api(project(":jdbc"))
    api(project(":jpa"))
    api(project(":jpa-hibernate"))
    api(project(":serialization"))
    api(project(":kotlin-module"))
    api(project(":record-support"))
    api(project(":codegen"))
    api(project(":openapi"))

    api(project(":format-json"))
    api(project(":format-yaml"))
    api(project(":format-xml"))
    api(project(":format-properties"))
    api(project(":format-toml"))
    api(project(":format-csv"))
    api(project(":format-ion"))
    api(project(":format-cbor"))
    api(project(":format-smile"))
    api(project(":format-avro"))
    api(project(":format-protobuf"))
}
