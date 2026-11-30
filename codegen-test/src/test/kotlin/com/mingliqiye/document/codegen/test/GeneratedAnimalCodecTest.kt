package com.mingliqiye.document.codegen.test

import com.mingliqiye.document.format.json.JsonMapper
import com.mingliqiye.document.generated.GeneratedBeanDocumentModule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GeneratedAnimalCodecTest {

    private val mapper = JsonMapper.builder()
        .addModule(GeneratedBeanDocumentModule())
        .build()

    @Test
    fun generatedSealedConverterRoundTrips() {
        val cat = GeneratedAnimal.Cat("mimi")
        val json = mapper.format(cat)
        assertEquals(cat, mapper.parse(json, GeneratedAnimal::class.java))

        val dog = GeneratedAnimal.Dog(3)
        assertEquals(dog, mapper.parse(mapper.format(dog), GeneratedAnimal::class.java))
    }

    @Test
    fun unknownDiscriminatorReturnsNull() {
        assertNull(mapper.parse("{\"kind\":\"unknown\"}", GeneratedAnimal::class.java))
    }
}
