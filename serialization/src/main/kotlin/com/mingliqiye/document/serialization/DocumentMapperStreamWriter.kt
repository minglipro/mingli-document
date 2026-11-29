package com.mingliqiye.document.serialization

import com.mingliqiye.document.contract.DocumentEnum
import com.mingliqiye.document.core.BinaryNode
import com.mingliqiye.document.core.Node
import com.mingliqiye.document.serialization.exception.DocumentSerializationException
import java.lang.reflect.Type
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
) {
    if (depth > MAX_SERIALIZATION_DEPTH) {
        throw DocumentSerializationException("Maximum serialization depth exceeded")
    }
    if (value != null && value !is Node) {
        propertySerializer(property)?.let { serializer ->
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
        val creator = beanCreator(bean.javaClass)
        for (accessor in beanMetadata(bean.javaClass).readableProperties) {
            val metadata = accessor.metadata
            val value = accessor.read(bean)
            if (!shouldWriteProperty(value, metadata, bean.javaClass)) {
                continue
            }
            writer.fieldName(serializedDocumentName(creator, metadata))
            val mark = path.mark()
            path.field(metadata.name)
            writeValue(
                value,
                seen,
                depth + 1,
                metadata,
                path,
                writer,
                metadata.type,
            )
            path.truncate(mark)
        }
        writer.endObject()
    }
}
