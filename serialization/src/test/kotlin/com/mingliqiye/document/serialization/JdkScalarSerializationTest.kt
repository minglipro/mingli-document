package com.mingliqiye.document.serialization

import com.mingliqiye.document.format.json.JsonMapper
import java.io.ByteArrayOutputStream
import java.net.URI
import java.nio.file.Path
import java.nio.file.Paths
import java.time.Duration
import java.util.Optional
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * JDK 类型按标量序列化测试。
 *
 * JDK 17+ 强封装下（`java.net` / `java.time` 等模块未 `opens`），反射 JDK 类型内部字段会抛
 * `InaccessibleObjectException`；本测试覆盖 URI / Path / Duration / Optional 等 JDK 类型在
 * 流式写出（`writeValue`）与 Node 树写出（`serializeValue`）两条路径都按 `toString()`
 * 输出为字符串，并保证两条路径结果一致。
 */
class JdkScalarSerializationTest {

    private val mapper = JsonMapper()

    /** Bean 的 URI 属性按字符串写出，不再展开为 JDK 内部字段对象。 */
    @Test
    fun uriPropertySerializesAsString() {
        val json = mapper.format(JdkScalarLink(1L, URI("https://example.com/a")))

        assertTrue(json.contains("\"url\":\"https://example.com/a\""))
        assertTrue(json.contains("\"id\":1"))
        assertTrue(!json.contains("\"url\":{"))
    }

    /** Path 与 Duration 属性按 `toString()` 写出；Path 是 Iterable，不能走集合递归。 */
    @Test
    fun pathAndDurationPropertiesSerializeAsStrings() {
        val json = mapper.format(JdkScalarMixed(Paths.get("tmp", "x"), Duration.ofSeconds(30)))

        assertTrue(json.contains("\"duration\":\"PT30S\""))
        assertTrue(json.contains("\"path\":\""))
        assertTrue(json.contains("tmp"))
        assertTrue(json.contains("x"))
        assertTrue(!json.contains("\"path\":{"))
    }

    /** 顶层 JDK 类型输出带引号的字符串，而不是反射出的对象。 */
    @Test
    fun topLevelJdkScalarsSerializeAsStrings() {
        assertEquals("\"https://example.com\"", mapper.format(URI("https://example.com")))
        assertEquals("\"PT30S\"", mapper.format(Duration.ofSeconds(30)))
        assertTrue(mapper.format(Optional.of("x")).contains("Optional[x]"))
    }

    /** 顶层 Path 也是标量字符串；Windows / Unix 分隔符不同，只断言首尾引号与内容片段。 */
    @Test
    fun topLevelPathSerializesAsString() {
        val json = mapper.format(Paths.get("tmp", "x"))

        assertTrue(json.startsWith("\""))
        assertTrue(json.endsWith("\""))
        assertTrue(json.contains("tmp"))
        assertTrue(json.contains("x"))
        assertTrue(!json.contains("{"))
    }

    /** 流式写出与 Node 树写出结果一致，两条路径都覆盖 JDK 标量分支。 */
    @Test
    fun streamingWriterMatchesTreeWriter() {
        val link = JdkScalarLink(1L, URI("https://example.com/a"))
        assertEquals(mapper.format(link), formatToStream(link))
        assertEquals(mapper.format(link), mapper.format(mapper.toNode(link)))

        val uri = URI("https://example.com")
        assertEquals(mapper.format(uri), formatToStream(uri))
        assertEquals(mapper.format(uri), mapper.format(mapper.toNode(uri)))
    }

    /** 集合中的 JDK 标量元素同样按字符串写出。 */
    @Test
    fun jdkScalarsInsideCollectionsSerializeAsStrings() {
        assertTrue(mapper.format(listOf(URI("https://a"))).contains("\"https://a\""))
        assertTrue(mapper.format(mapOf("duration" to Duration.ofSeconds(30))).contains("\"PT30S\""))
    }

    private fun formatToStream(value: Any?): String {
        val output = ByteArrayOutputStream()
        mapper.format(value, output)
        return output.toByteArray().toString(Charsets.UTF_8)
    }
}

private class JdkScalarLink(val id: Long, val url: URI)

private class JdkScalarMixed(val path: Path, val duration: Duration)
