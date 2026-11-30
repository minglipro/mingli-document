package com.mingliqiye.document.annotation

/**
 * 为 Kotlin Bean 生成编译期 serializer / deserializer。
 *
 * 该注解由 `codegen` 模块的 KSP 处理器读取；生成代码直接读写文档 Node，
 * 不经过通用运行期反射路径。只适用于 public Kotlin 顶层或嵌套类。
 *
 * @param converterPackage 生成转换器的包名
 * @param converterName 生成转换器类名；为空时使用 `<类名>DocumentConverter`
 * @param moduleName 生成模块类名；为空时使用共享的 `GeneratedDocumentModule`
 */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.SOURCE)
public annotation class DocumentBeanCodec(
    public val converterPackage: String = "com.mingliqiye.document.generated",
    public val converterName: String = "",
    public val moduleName: String = "",
)
