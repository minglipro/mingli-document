package com.mingliqiye.document.serialization

import com.mingliqiye.document.contract.DocumentEnum
import com.mingliqiye.document.core.DocumentTypeReference
import com.mingliqiye.document.format.json.JsonMapper
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DocumentEnumTest {

    enum class Status(val code: String) : DocumentEnum<String> {
        ACTIVE("active"),
        DISABLED("disabled"),
        ;

        override fun getEnumValue(): String = code
    }

    enum class Level(val code: Int) : DocumentEnum<Int> {
        LOW(1),
        HIGH(9),
        ;

        override fun getEnumValue(): Int = code
    }

    enum class Plain {
        FIRST,
        SECOND,
    }

    class StringHolder {
        var status: Status? = null
    }

    class IntHolder {
        var level: Level? = null
    }

    class PlainHolder {
        var value: Plain? = null
    }

    private val mapper = JsonMapper()

    @Test
    fun enumValueIsSerializedInsteadOfName() {
        assertEquals("\"active\"", mapper.format(Status.ACTIVE))
        assertEquals("\"disabled\"", mapper.format(Status.DISABLED))
        assertEquals("9", mapper.format(Level.HIGH))
    }

    @Test
    fun enumValueIsDeserialized() {
        assertEquals(Status.ACTIVE, mapper.parse("\"active\"", Status::class.java))
        assertEquals(Status.DISABLED, mapper.parse("\"disabled\"", Status::class.java))
        assertEquals(Level.HIGH, mapper.parse("9", Level::class.java))
    }

    @Test
    fun beanPropertyUsesEnumValue() {
        val holder = StringHolder().apply { status = Status.ACTIVE }
        val json = mapper.format(holder)

        assertEquals("""{"status":"active"}""", json)
        assertEquals(Status.ACTIVE, mapper.parse(json, StringHolder::class.java).status)
    }

    @Test
    fun integerValueBeanPropertyUsesEnumValue() {
        val holder = IntHolder().apply { level = Level.HIGH }
        val json = mapper.format(holder)

        assertEquals("""{"level":9}""", json)
        assertEquals(Level.HIGH, mapper.parse(json, IntHolder::class.java).level)
    }

    @Test
    fun plainEnumFallsBackToName() {
        val holder = PlainHolder().apply { value = Plain.SECOND }
        val json = mapper.format(holder)

        assertEquals("""{"value":"SECOND"}""", json)
        assertEquals(Plain.SECOND, mapper.parse(json, PlainHolder::class.java).value)
    }

    @Test
    fun nodePathUsesEnumValue() {
        val node = mapper.toNode(Status.ACTIVE)

        assertEquals("active", node.asString())
        assertEquals(Status.ACTIVE, mapper.fromNode(node, Status::class.java))
    }

    @Test
    fun mapKeyUsesEnumValue() {
        val node = mapper.toNode(mapOf(Status.ACTIVE to "x"))
        assertTrue(node.asObject().containsKey("active"))

        val restored = mapper.fromNode(
            node,
            DocumentTypeReference.mapType(Status::class.java, String::class.java),
        )
        assertEquals("x", restored[Status.ACTIVE])
    }
}
