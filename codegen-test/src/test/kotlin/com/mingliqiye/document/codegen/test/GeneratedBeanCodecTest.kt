package com.mingliqiye.document.codegen.test

import com.mingliqiye.document.format.json.JsonMapper
import com.mingliqiye.document.generated.GeneratedBeanDocumentModule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GeneratedBeanCodecTest {

    @Test
    fun generatedScalarConverterRoundTrips() {
        val mapper = JsonMapper.builder()
            .addModule(GeneratedBeanDocumentModule())
            .build()
        val source = GeneratedUser(
            1, "小于", true, 1.5, null, listOf("a", "b"), GeneratedStatus.ACTIVE,
            GeneratedAddress("杭州"), mapOf("k" to "v"), "小于", GeneratedMoney(1999), GeneratedWrapper("wrapped"), mapOf(1 to "one", 2 to "two"),
        )

        val json = mapper.format(source)
        val restored = mapper.parse(json, GeneratedUser::class.java)

        assertTrue(json.contains("\"user_name\""))
        assertTrue(json.contains("\"display_name\""))
        assertTrue(!json.contains("nickname"))
        assertEquals(source, restored)
        assertNull(restored.nickname)
    }
}
