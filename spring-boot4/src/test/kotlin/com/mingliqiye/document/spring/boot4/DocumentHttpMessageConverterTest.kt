package com.mingliqiye.document.spring.boot4

import com.mingliqiye.document.format.json.JsonMapper
import com.mingliqiye.document.format.xml.XmlMapper
import com.mingliqiye.document.spring.boot4.autoconfigure.DocumentHttpMessageConverter
import org.springframework.core.io.FileSystemResource
import org.springframework.http.MediaType
import org.springframework.mock.http.MockHttpInputMessage
import org.springframework.mock.http.MockHttpOutputMessage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

public class SpringSample {
    public var name: String = ""
    public var age: Int = 0

    override fun equals(other: Any?): Boolean = other is SpringSample && other.name == name && other.age == age

    override fun hashCode(): Int = 31 * name.hashCode() + age
}

class DocumentHttpMessageConverterTest {

    private fun jsonConverter(): DocumentHttpMessageConverter = DocumentHttpMessageConverter(
        JsonMapper(),
        MediaType.APPLICATION_JSON,
        MediaType.parseMediaType("application/*+json"),
    )

    private fun xmlConverter(): DocumentHttpMessageConverter = DocumentHttpMessageConverter(
        XmlMapper(),
        MediaType.APPLICATION_XML,
        MediaType.TEXT_XML,
        MediaType.parseMediaType("application/*+xml"),
    )

    @Test
    fun jsonConverterRoundTrips() {
        val converter = jsonConverter()
        val source = SpringSample().apply {
            name = "小于"
            age = 18
        }
        val output = MockHttpOutputMessage()

        converter.write(source, MediaType.APPLICATION_JSON, output)
        val json = output.bodyAsString
        assertTrue(json.contains("\"name\""))
        assertTrue(json.contains("\"age\""))

        val input = MockHttpInputMessage(output.bodyAsBytes)
        assertEquals(source, converter.read(SpringSample::class.java, input))
    }

    @Test
    fun xmlConverterRoundTrips() {
        val converter = xmlConverter()
        val source = SpringSample().apply {
            name = "小于"
            age = 18
        }
        val output = MockHttpOutputMessage()

        converter.write(source, MediaType.APPLICATION_XML, output)
        assertTrue(output.bodyAsString.contains("小于"))

        val input = MockHttpInputMessage(output.bodyAsBytes)
        assertEquals(source, converter.read(SpringSample::class.java, input))
    }

    @Test
    fun jsonConverterSupportsJsonSuffixMediaTypes() {
        val converter = jsonConverter()
        assertTrue(converter.canWrite(SpringSample::class.java, MediaType.APPLICATION_JSON))
        assertTrue(converter.canWrite(SpringSample::class.java, MediaType.parseMediaType("application/problem+json")))
        assertTrue(converter.canWrite(SpringSample::class.java, MediaType.APPLICATION_XML).not())
    }

    @Test
    fun converterRejectsResourceTypes() {
        val converter = jsonConverter()
        assertFalse(converter.canWrite(java.io.File::class.java, MediaType.APPLICATION_JSON))
        assertFalse(converter.canWrite(java.nio.file.Path::class.java, MediaType.APPLICATION_JSON))
        assertFalse(converter.canWrite(java.net.URI::class.java, MediaType.APPLICATION_JSON))
        assertFalse(converter.canWrite(java.net.URL::class.java, MediaType.APPLICATION_JSON))
        assertFalse(
            converter.canWrite(FileSystemResource::class.java, MediaType.APPLICATION_JSON),
        )
        assertFalse(converter.canWrite(java.io.ByteArrayInputStream::class.java, MediaType.APPLICATION_JSON))
        assertTrue(converter.canWrite(SpringSample::class.java, MediaType.APPLICATION_JSON))
        assertTrue(converter.canWrite(java.util.ArrayList::class.java, MediaType.APPLICATION_JSON))
    }

    @Test
    fun xmlConverterSupportsXmlMediaTypes() {
        val converter = xmlConverter()
        assertTrue(converter.canWrite(SpringSample::class.java, MediaType.APPLICATION_XML))
        assertTrue(converter.canWrite(SpringSample::class.java, MediaType.TEXT_XML))
        assertTrue(converter.canWrite(SpringSample::class.java, MediaType.parseMediaType("application/problem+xml")))
    }
}
