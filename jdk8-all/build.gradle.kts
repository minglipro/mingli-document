import org.gradle.api.attributes.LibraryElements
import org.gradle.jvm.tasks.Jar
import java.util.zip.ZipFile

plugins {
    kotlin("jvm")
    id("org.jlleitschuh.gradle.ktlint")
}

tasks.withType<Jar>().configureEach {
    archiveBaseName.set("mingli-document-jdk8-all")
}

kotlin {
    // 只聚合 JDK 8 可用的模块，主字节码保持 JDK 8。
    jvmToolchain(8)
    explicitApi()
}

dependencies {
    api(project(":annotation"))
    api(project(":contract"))
    api(project(":exception"))
    api(project(":core"))
    api(project(":schema"))
    api(project(":schema-registry"))
    api(project(":jdbc"))
    api(project(":serialization"))
    api(project(":kotlin-module"))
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

/**
 * 校验聚合依赖的 class 文件主版本不超过 52（JDK 8）。
 */
tasks.register("verifyJdk8Classpath") {
    group = "verification"
    description = "Verifies that every jar on the aggregate runtime classpath targets JDK 8 or lower."
    dependsOn(tasks.named("jar"))
    doLast {
        val jars = LinkedHashSet<java.io.File>()
        jars.addAll(
            configurations.runtimeClasspath.get().incoming.artifactView {
                attributes {
                    attribute(
                        LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE,
                        objects.named(LibraryElements::class.java, LibraryElements.JAR),
                    )
                }
            }.files.files,
        )
        jars.add(tasks.named<Jar>("jar").get().archiveFile.get().asFile)
        val tooNew = ArrayList<String>()
        for (jar in jars.filter { it.extension == "jar" }) {
            ZipFile(jar).use { zip ->
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    if (!entry.name.endsWith(".class") ||
                        entry.name.startsWith("META-INF/versions/") ||
                        entry.name == "module-info.class"
                    ) {
                        continue
                    }
                    val bytes = zip.getInputStream(entry).use { it.readNBytes(8) }
                    if (bytes.size < 8) {
                        continue
                    }
                    val major = ((bytes[6].toInt() and 0xFF) shl 8) or (bytes[7].toInt() and 0xFF)
                    if (major > 52) {
                        tooNew.add("${jar.name}:${entry.name} (major=$major)")
                        break
                    }
                }
            }
        }
        require(tooNew.isEmpty()) {
            "JDK 8 aggregate contains newer classes:\n" + tooNew.joinToString("\n")
        }
    }
}
