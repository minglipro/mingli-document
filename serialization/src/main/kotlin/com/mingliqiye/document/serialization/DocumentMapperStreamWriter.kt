package com.mingliqiye.document.serialization

import com.mingliqiye.document.annotation.DocumentIncludePolicy
import com.mingliqiye.document.contract.DocumentEnum
import com.mingliqiye.document.core.BinaryNode
import com.mingliqiye.document.core.Node
import com.mingliqiye.document.serialization.exception.DocumentSerializationException
import java.lang.reflect.Type
import java.nio.file.Path
import java.util.IdentityHashMap
import java.lang.reflect.Array as ReflectArray

/**
 * [DocumentMapperCore] 的 `DocumentValueWriter` 流式写出路径：
 * 值/Bean/集合/Map/数组直接写出（不构建完整 Node 树）。
 *
 * 供 `writeTo`（公开 API）与各格式流式 Token Writer 使用；只含 `internal` 顶层扩展。
 */

internal fun DocumentMapperCore.writeNumberValue(value: Number, writer: DocumentValueWriter) {
    when (value) {
        is Int -> writer.writeInt(value)
        is Long -> writer.writeLong(value)
        is Short -> writer.writeInt(value.toInt())
        is Byte -> writer.writeInt(value.toInt())
        is Double -> writer.writeDouble(value)
        else -> writer.writeNumber(serializeNumberRaw(value))
    }
}

internal fun DocumentMapperCore.writeValue(
    value: Any?,
    seen: IdentityHashMap<Any, Boolean>,
    depth: Int,
    property: DocumentProperty?,
    path: DecodePath,
    writer: DocumentValueWriter,
    declaredType: Type? = property?.type,
    polymorphic: Boolean = true,
    precomputedSerializer: DocumentBaseSerializer<*>? = null,
) {
    if (depth > MAX_SERIALIZATION_DEPTH) {
        throw DocumentSerializationException("Maximum serialization depth exceeded")
    }
    if (value != null && value !is Node) {
        val propertySerializer = precomputedSerializer ?: propertySerializer(property)
        propertySerializer?.let { serializer ->
            writer.writeNode(serializeWithSerializer(serializer, value, property, path.toString()))
            return
        }
        if (polymorphic && mapperConfiguration.hasSubtypes) {
            polymorphicRegistry(declaredType, value.javaClass)?.let { registry ->
                writer.writeNode(
                    serializePolymorphic(value, registry, declaredType, seen, depth, property, path.toString()),
                )
                return
            }
        }
        val serializer = if (hasSerializers) {
            findSerializer(property?.getRawType() ?: value.javaClass)
                ?: findSerializer(value.javaClass)
        } else {
            null
        }
        if (serializer != null) {
            writer.writeNode(serializeWithSerializer(serializer, value, property, path.toString()))
            return
        }
    }
    when (value) {
        null -> writer.writeNull()
        is Node -> writer.writeNode(value)
        is ByteArray -> writer.writeNode(BinaryNode.of(value))
        is CharSequence -> writer.writeString(value.toString())
        is Char -> writer.writeString(value.toString())
        is Boolean -> writer.writeBoolean(value)
        is Number -> writeNumberValue(value, writer)
        is Enum<*> -> {
            if (value is DocumentEnum<*>) {
                val enumValue = value.getEnumValue()
                if (enumValue == null) {
                    writer.writeNull()
                } else {
                    writeValue(
                        enumValue,
                        seen,
                        depth + 1,
                        null,
                        path,
                        writer,
                        documentEnumValueType(value.javaClass),
                        polymorphic = false,
                    )
                }
            } else {
                writer.writeString(value.name)
            }
        }
        // Path 是 Iterable，必须在集合分支之前按标量写出，否则会迭代出 Path 元素并无限递归。
        is Path -> writer.writeString(value.toString())
        is Map<*, *> -> {
            val valueType = mapValueType(declaredType)
            writer.startObject()
            for ((key, child) in value) {
                val fieldName = if (key is DocumentEnum<*>) {
                    key.getEnumValue()?.toString() ?: "null"
                } else {
                    key?.toString() ?: "null"
                }
                writer.fieldName(fieldName)
                val mark = path.mark()
                path.field(fieldName)
                writeValue(child, seen, depth + 1, null, path, writer, valueType)
                path.truncate(mark)
            }
            writer.endObject()
        }

        is Iterable<*> -> {
            val elementType = elementType(declaredType)
            writer.startArray()
            for (element in value) {
                val mark = path.mark()
                path.literal("[]")
                writeValue(element, seen, depth + 1, null, path, writer, elementType)
                path.truncate(mark)
            }
            writer.endArray()
        }

        is Array<*> -> {
            val componentType = elementType(declaredType) ?: value.javaClass.componentType
            writer.startArray()
            for (element in value) {
                val mark = path.mark()
                path.literal("[]")
                writeValue(element, seen, depth + 1, null, path, writer, componentType)
                path.truncate(mark)
            }
            writer.endArray()
        }

        else -> {
            val type = value.javaClass
            if (type.isArray) {
                writeReflectArray(value, seen, depth, path, writer, declaredType)
            } else if (isJdkScalarType(type)) {
                writer.writeString(value.toString())
            } else {
                writeBean(value, seen, depth, path, writer)
            }
        }
    }
}

internal fun DocumentMapperCore.writeReflectArray(
    value: Any,
    seen: IdentityHashMap<Any, Boolean>,
    depth: Int,
    path: DecodePath,
    writer: DocumentValueWriter,
    declaredType: Type?,
) {
    val length = ReflectArray.getLength(value)
    val componentType = elementType(declaredType) ?: value.javaClass.componentType
    writer.startArray()
    for (index in 0 until length) {
        val mark = path.mark()
        path.index(index)
        writeValue(ReflectArray.get(value, index), seen, depth + 1, null, path, writer, componentType)
        path.truncate(mark)
    }
    writer.endArray()
}

internal fun DocumentMapperCore.writeBean(
    bean: Any,
    seen: IdentityHashMap<Any, Boolean>,
    depth: Int,
    path: DecodePath,
    writer: DocumentValueWriter,
) {
    withCycleCheck(bean, seen) {
        writer.startObject()
        val metadata = beanMetadata(bean.javaClass)
        for (plan in metadata.writerPlans) {
            val value = plan.accessor.read(bean)
            if (!shouldWrite(plan, value)) {
                continue
            }
            writer.fieldName(plan.documentName)
            val property = plan.metadata
            if (plan.writeKind != BeanWriteKind.GENERIC) {
                writeScalarValue(plan.writeKind, value, writer)
                continue
            }
            val mark = path.mark()
            path.field(property.name)
            writeValue(
                value,
                seen,
                depth + 1,
                property,
                path,
                writer,
                property.type,
                precomputedSerializer = plan.serializer,
            )
            path.truncate(mark)
        }
        writer.endObject()
    }
}

private fun writeScalarValue(kind: BeanWriteKind, value: Any?, writer: DocumentValueWriter) {
    if (value == null) {
        writer.writeNull()
        return
    }
    when (kind) {
        BeanWriteKind.STRING -> writer.writeString(value.toString())
        BeanWriteKind.BOOLEAN -> writer.writeBoolean(value as Boolean)
        BeanWriteKind.INT -> writer.writeInt((value as Number).toInt())
        BeanWriteKind.LONG -> writer.writeLong((value as Number).toLong())
        BeanWriteKind.DOUBLE -> writer.writeDouble((value as Number).toDouble())
        BeanWriteKind.GENERIC -> error("not a scalar plan")
    }
}

private fun DocumentMapperCore.shouldWrite(plan: BeanWriterPlan, value: Any?): Boolean = when (plan.includePolicy) {
    DocumentIncludePolicy.ALWAYS -> true
    DocumentIncludePolicy.NON_NULL -> value != null
    DocumentIncludePolicy.NON_EMPTY -> !isEmptyPropertyValue(value)
    null, DocumentIncludePolicy.USE_DEFAULTS -> mapperConfiguration.writeNulls || value != null
    else -> mapperConfiguration.writeNulls || value != null
}
