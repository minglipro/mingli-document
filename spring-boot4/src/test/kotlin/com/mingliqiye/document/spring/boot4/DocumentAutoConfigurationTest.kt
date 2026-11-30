package com.mingliqiye.document.spring.boot4

import com.mingliqiye.document.format.csv.CsvMapper
import com.mingliqiye.document.format.json.JsonMapper
import com.mingliqiye.document.format.properties.PropertiesMapper
import com.mingliqiye.document.format.toml.TomlMapper
import com.mingliqiye.document.format.xml.XmlMapper
import com.mingliqiye.document.format.yaml.YamlMapper
import com.mingliqiye.document.serialization.PropertyNamingStrategy
import com.mingliqiye.document.spring.boot4.autoconfigure.DocumentConfigAutoConfiguration
import com.mingliqiye.document.spring.boot4.autoconfigure.DocumentConfigProperties
import com.mingliqiye.document.spring.boot4.autoconfigure.DocumentCsvConfigProperties
import com.mingliqiye.document.spring.boot4.autoconfigure.DocumentCsvMapperAutoConfiguration
import com.mingliqiye.document.spring.boot4.autoconfigure.DocumentJsonConfigProperties
import com.mingliqiye.document.spring.boot4.autoconfigure.DocumentJsonMapperAutoConfiguration
import com.mingliqiye.document.spring.boot4.autoconfigure.DocumentKotlinAutoConfiguration
import com.mingliqiye.document.spring.boot4.autoconfigure.DocumentPropertiesConfigProperties
import com.mingliqiye.document.spring.boot4.autoconfigure.DocumentPropertiesMapperAutoConfiguration
import com.mingliqiye.document.spring.boot4.autoconfigure.DocumentTomlConfigProperties
import com.mingliqiye.document.spring.boot4.autoconfigure.DocumentTomlMapperAutoConfiguration
import com.mingliqiye.document.spring.boot4.autoconfigure.DocumentXmlConfigProperties
import com.mingliqiye.document.spring.boot4.autoconfigure.DocumentXmlMapperAutoConfiguration
import com.mingliqiye.document.spring.boot4.autoconfigure.DocumentYamlConfigProperties
import com.mingliqiye.document.spring.boot4.autoconfigure.DocumentYamlMapperAutoConfiguration
import org.springframework.boot.autoconfigure.AutoConfigurations
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class DocumentAutoConfigurationTest {

    private val contextRunner = ApplicationContextRunner()
        .withConfiguration(
            AutoConfigurations.of(
                DocumentConfigAutoConfiguration::class.java,
                DocumentJsonMapperAutoConfiguration::class.java,
                DocumentXmlMapperAutoConfiguration::class.java,
                DocumentKotlinAutoConfiguration::class.java,
                DocumentYamlMapperAutoConfiguration::class.java,
                DocumentTomlMapperAutoConfiguration::class.java,
                DocumentCsvMapperAutoConfiguration::class.java,
                DocumentPropertiesMapperAutoConfiguration::class.java,
            ),
        )

    @Test
    fun autoConfigurationCreatesAllTextMappersAndWebConfigurers() {
        contextRunner.run { context ->
            assertNotNull(context.getBean(JsonMapper::class.java))
            assertNotNull(context.getBean(XmlMapper::class.java))
            assertNotNull(context.getBean(YamlMapper::class.java))
            assertNotNull(context.getBean(TomlMapper::class.java))
            assertNotNull(context.getBean(CsvMapper::class.java))
            assertNotNull(context.getBean(PropertiesMapper::class.java))
            assertEquals(6, context.getBeansOfType(WebMvcConfigurer::class.java).size)
        }
    }

    @Test
    fun documentConfigPropertiesAreBound() {
        contextRunner
            .withPropertyValues(
                "document.config.naming-strategy=snake_case",
                "document.config.fail-on-unknown-fields=true",
                "document.config.max-input-size=4096",
            )
            .run { context ->
                val properties = context.getBean(DocumentConfigProperties::class.java)
                assertEquals(PropertyNamingStrategy.SNAKE_CASE, properties.namingStrategy)
                assertEquals(true, properties.failOnUnknownFields)
                assertEquals(4096L, properties.maxInputSize)
            }
    }

    @Test
    fun documentConfigIsAppliedToMapper() {
        contextRunner
            .withPropertyValues("document.config.naming-strategy=snake_case")
            .run { context ->
                val mapper = context.getBean(JsonMapper::class.java)
                val json = mapper.format(NamingSample().apply { firstName = "小于" })
                assertTrue(json.contains("\"first_name\""))
            }
    }

    @Test
    fun formatSpecificConfigPropertiesAreBound() {
        contextRunner
            .withPropertyValues(
                "document.config.json.pretty=true",
                "document.config.xml.root-name=root",
                "document.config.yaml.indent=4",
                "document.config.toml.max-depth=64",
                "document.config.csv.delimiter=;",
                "document.config.properties.path-separator=/",
            )
            .run { context ->
                assertEquals(true, context.getBean(DocumentJsonConfigProperties::class.java).pretty)
                assertEquals("root", context.getBean(DocumentXmlConfigProperties::class.java).rootName)
                assertEquals(4, context.getBean(DocumentYamlConfigProperties::class.java).indent)
                assertEquals(64, context.getBean(DocumentTomlConfigProperties::class.java).maxDepth)
                assertEquals(';', context.getBean(DocumentCsvConfigProperties::class.java).delimiter)
                assertEquals("/", context.getBean(DocumentPropertiesConfigProperties::class.java).pathSeparator)

                val json = context.getBean(JsonMapper::class.java)
                    .format(NamingSample().apply { firstName = "小于" })
                assertTrue(json.contains("\n"))

                val xml = context.getBean(XmlMapper::class.java)
                    .format(NamingSample().apply { firstName = "小于" })
                assertTrue(xml.contains("<root>"))
            }
    }

    @Test
    fun kotlinModuleIsAppliedToMappers() {
        contextRunner.run { context ->
            val mapper = context.getBean(JsonMapper::class.java)
            val user = mapper.parse("{\"name\":\"小于\"}", KotlinUser::class.java)
            assertEquals("小于", user.name)
        }
    }

    private class NamingSample {
        var firstName: String = ""
    }

    private data class KotlinUser(val name: String)

    @Test
    fun formatAutoconfigureCanBeDisabled() {
        contextRunner
            .withPropertyValues("document.config.json.autoconfigure=false")
            .run { context ->
                assertTrue(context.getBeanNamesForType(JsonMapper::class.java).isEmpty())
            }
    }
}
