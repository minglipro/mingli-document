package com.mingliqiye.document.serialization

import com.mingliqiye.document.format.json.JsonMapper
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DocumentMapperApiSplitTest {

    private val mapper = JsonMapper()

    @Test
    fun mapperImplementsEverySplitApi() {
        assertTrue(mapper is DocumentMapperApi)
        assertTrue(mapper is DocumentMapperSerializeApi)
        assertTrue(mapper is DocumentMapperDeserializeApi)
        assertTrue(mapper is DocumentMapperTextApi)
        assertTrue(mapper is DocumentMapperStreamApi)
        assertTrue(mapper is DocumentMapperParseApi)
        assertTrue(mapper is DocumentMapperFormatApi)
    }

    class Holder {
        var name: String? = null
    }

    @Test
    fun splitApisCanBeUsedIndependently() {
        val serialize: DocumentMapperSerializeApi = mapper
        val deserialize: DocumentMapperDeserializeApi = mapper
        val parse: DocumentMapperParseApi = mapper
        val format: DocumentMapperFormatApi = mapper

        val node = serialize.toNode(Holder().apply { name = "小于" })
        assertEquals("小于", deserialize.fromNode(node, Holder::class.java).name)
        assertEquals("小于", parse.parse("\"小于\"", String::class.java))
        assertEquals("\"小于\"", format.format("小于"))
    }
}
