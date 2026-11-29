package com.mingliqiye.document.annotation

import com.mingliqiye.document.contract.DocumentBaseSerializer
import kotlin.reflect.KClass

/**
 * 指定字段/属性使用的单向序列化器。
 *
 * 优先级高于 [DocumentConverter] 与 Mapper 全局转换器。
 * 实现类需实现 `serialization` 模块的 `DocumentBaseSerializer`。
 *
 * @property value 序列化器实现类
 */
@Retention(AnnotationRetention.RUNTIME)
@Target(
    AnnotationTarget.FIELD,
    AnnotationTarget.PROPERTY_GETTER,
    AnnotationTarget.PROPERTY_SETTER,
    AnnotationTarget.FUNCTION,
)
public annotation class DocumentSerializer(
    val value: KClass<out DocumentBaseSerializer<*>>,
)
