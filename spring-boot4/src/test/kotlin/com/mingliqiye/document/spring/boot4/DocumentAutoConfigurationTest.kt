package com.mingliqiye.document.spring.boot4

import com.mingliqiye.document.format.json.JsonMapper
import com.mingliqiye.document.format.xml.XmlMapper
import com.mingliqiye.document.spring.boot4.autoconfigure.DocumentJsonMapperAutoConfiguration
import com.mingliqiye.document.spring.boot4.autoconfigure.DocumentKotlinAutoConfiguration
import com.mingliqiye.document.spring.boot4.autoconfigure.DocumentXmlMapperAutoConfiguration
import org.springframework.boot.autoconfigure.AutoConfigurations
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class DocumentAutoConfigurationTest {

    private val contextRunner = ApplicationContextRunner()
        .withConfiguration(
            AutoConfigurations.of(
                DocumentJsonMapperAutoConfiguration::class.java,
                DocumentXmlMapperAutoConfiguration::class.java,
                DocumentKotlinAutoConfiguration::class.java,
            ),
        )

    @Test
    fun autoConfigurationCreatesMappersAndWebConfigurers() {
        contextRunner.run { context ->
            assertNotNull(context.getBean(JsonMapper::class.java))
            assertNotNull(context.getBean(XmlMapper::class.java))
            assertEquals(2, context.getBeansOfType(WebMvcConfigurer::class.java).size)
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

    private data class KotlinUser(val name: String)
}
