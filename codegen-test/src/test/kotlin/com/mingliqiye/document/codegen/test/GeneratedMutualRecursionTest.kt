package com.mingliqiye.document.codegen.test

import com.mingliqiye.document.format.json.JsonMapper
import com.mingliqiye.document.generated.GeneratedBeanDocumentModule
import kotlin.test.Test
import kotlin.test.assertEquals

class GeneratedMutualRecursionTest {

    private val mapper = JsonMapper.builder()
        .addModule(GeneratedBeanDocumentModule())
        .build()

    @Test
    fun generatedMutualRecursionRoundTrips() {
        val source = GeneratedA(
            "a",
            GeneratedB(1, GeneratedA("inner", null)),
        )
        val json = mapper.format(source)
        assertEquals(source, mapper.parse(json, GeneratedA::class.java))
    }
}
