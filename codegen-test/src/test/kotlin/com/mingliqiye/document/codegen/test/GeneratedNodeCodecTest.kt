package com.mingliqiye.document.codegen.test

import com.mingliqiye.document.format.json.JsonMapper
import com.mingliqiye.document.generated.GeneratedBeanDocumentModule
import com.mingliqiye.document.serialization.exception.DocumentSerializationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class GeneratedNodeCodecTest {

    private val mapper = JsonMapper.builder()
        .addModule(GeneratedBeanDocumentModule())
        .build()

    @Test
    fun generatedRecursiveBeanRoundTrips() {
        val source = GeneratedNode("a", GeneratedNode("b", null))
        val json = mapper.format(source)
        assertEquals(source, mapper.parse(json, GeneratedNode::class.java))
    }

    @Test
    fun generatedConverterDetectsCircularReference() {
        val self = GeneratedNode("self", null)
        self.child = self
        assertFailsWith<DocumentSerializationException> {
            mapper.format(self)
        }
    }
}
