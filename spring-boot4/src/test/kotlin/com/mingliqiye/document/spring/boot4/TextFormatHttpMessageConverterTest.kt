package com.mingliqiye.document.spring.boot4

import com.mingliqiye.document.format.properties.PropertiesMapper
import com.mingliqiye.document.format.toml.TomlMapper
import com.mingliqiye.document.format.yaml.YamlMapper
import com.mingliqiye.document.spring.boot4.autoconfigure.DocumentHttpMessageConverter
import org.springframework.http.MediaType
import org.springframework.mock.http.MockHttpInputMessage
import org.springframework.mock.http.MockHttpOutputMessage
import kotlin.test.Test
import kotlin.test.assertEquals

class TextFormatHttpMessageConverterTest {

    private val source = SpringSample().apply {
        name = "小于"
        age = 18
    }

    @Test
    fun yamlConverterRoundTrips() {
        assertRoundTrip(
            DocumentHttpMessageConverter(
                YamlMapper(),
                MediaType.parseMediaType("application/yaml"),
                MediaType.parseMediaType("text/yaml"),
            ),
            MediaType.parseMediaType("application/yaml"),
        )
    }

    @Test
    fun tomlConverterRoundTrips() {
        assertRoundTrip(
            DocumentHttpMessageConverter(
                TomlMapper(),
                MediaType.parseMediaType("application/toml"),
            ),
            MediaType.parseMediaType("application/toml"),
        )
    }

    @Test
    fun propertiesConverterRoundTrips() {
        assertRoundTrip(
            DocumentHttpMessageConverter(
                PropertiesMapper(),
                MediaType.parseMediaType("application/x-java-properties"),
            ),
            MediaType.parseMediaType("application/x-java-properties"),
        )
    }

    private fun assertRoundTrip(converter: DocumentHttpMessageConverter, mediaType: MediaType) {
        val output = MockHttpOutputMessage()
        converter.write(source, mediaType, output)
        val input = MockHttpInputMessage(output.bodyAsBytes)
        assertEquals(source, converter.read(SpringSample::class.java, input))
    }
}
