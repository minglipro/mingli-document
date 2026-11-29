package com.mingliqiye.document.serialization

import com.mingliqiye.document.annotation.DocumentCreator
import com.mingliqiye.document.core.Node
import com.mingliqiye.document.serialization.exception.DocumentSerializationException
import java.lang.reflect.GenericArrayType
import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type
import java.lang.reflect.TypeVariable
import java.lang.reflect.WildcardType
import java.math.BigDecimal
import java.math.BigInteger
import java.lang.reflect.Array as ReflectArray

/**
 * [DocumentMapperCore] 的 `DocumentValueReader` 流式读取路径：
 * 值/对象/集合/Map/数组读取与 Bean 字段填充。
 *
 * 供 `readFrom`（公开 API）与流式 instantiator 路径使用；只含 `internal` 顶层扩展。
 */

internal fun DocumentMapperCore.readValue(
    reader: DocumentValueReader,
    type: Type,
    property: DocumentProperty?,
    path: String,
): Any? {
    if (reader.tryReadNull()) {
        if (type is Class<*> && type.isPrimitive) {
            return nullPrimitiveValue(type, path)
        }
        return null
    }
    val rawType = when (type) {
        is Class<*> -> type
        is ParameterizedType -> type.rawType as? Class<*>
        else -> null
    }
    if (rawType != null) {
        propertyDeserializer(property)?.let { deserializer ->
            return deserializeWithDeserializer(deserializer, reader.readNode(), property, path)
        }
        if (mapperConfiguration.hasSubtypes) {
            mapperConfiguration.subtypeRegistry(rawType)?.let { registry ->
                return deserializePolymorphic(reader.readNode(), registry, path, property)
            }
        }
        findDeserializer(rawType)?.let { deserializer ->
            return deserializeWithDeserializer(deserializer, reader.readNode(), property, path)
        }
        if (beanCreator(rawType) != null) {
            return readBean(reader, rawType, path)
        }
        if (beanBuilderFor(rawType) != null) {
            return readBean(reader, rawType, path)
        }
        if (objectInstantiator?.canInstantiate(rawType) == true) {
            val streamed = objectInstantiator.instantiate(
                reader,
                rawType,
                DefaultStreamingInstantiationContext(this, path),
            )
            if (streamed != null) {
                return streamed
            }
            return deserializeValue(reader.readNode(), type, path, property)
        }
    }
    return when (type) {
        is Class<*> -> readClass(reader, type, path)
        is ParameterizedType -> readParameterized(reader, type, path)
        is GenericArrayType -> readReflectArray(reader, type.genericComponentType, path)
        is WildcardType -> {
            val upperBound = type.upperBounds.firstOrNull() ?: Any::class.java
            readValue(reader, upperBound, property, path)
        }

        is TypeVariable<*> -> {
            val bound = type.bounds.firstOrNull() ?: Any::class.java
            readValue(reader, bound, property, path)
        }

        else -> throw DocumentSerializationException("Unsupported type at $path: $type")
    }
}

internal fun DocumentMapperCore.readClass(reader: DocumentValueReader, type: Class<*>, path: String): Any? {
    if (Node::class.java.isAssignableFrom(type) || type == Any::class.java) {
        return reader.readNode()
    }
    return when {
        type == ByteArray::class.java -> binaryValue(reader.readNode(), path)
        type == String::class.java || type == CharSequence::class.java -> reader.readString()
        type == Char::class.java || type == Character::class.java -> readCharacter(reader, path)
        type == Boolean::class.java || type == java.lang.Boolean::class.java -> reader.readBoolean()
        type == Byte::class.java || type == java.lang.Byte::class.java -> readNumberValue(reader, type)
        type == Short::class.java || type == java.lang.Short::class.java -> readNumberValue(reader, type)
        type == Int::class.java || type == java.lang.Integer::class.java -> readNumberValue(reader, type)
        type == Long::class.java || type == java.lang.Long::class.java -> readNumberValue(reader, type)
        type == Float::class.java || type == java.lang.Float::class.java -> readNumberValue(reader, type)
        type == Double::class.java || type == java.lang.Double::class.java -> readNumberValue(reader, type)
        type == BigDecimal::class.java -> readNumberValue(reader, type)
        type == BigInteger::class.java -> readNumberValue(reader, type)
        type == Number::class.java -> readNumberValue(reader, type)
        type.isEnum -> readDocumentEnum(type, reader, path)
        type.isArray -> readReflectArray(reader, type.componentType, path)
        Collection::class.java.isAssignableFrom(type) -> readCollection(reader, Any::class.java, type, path)
        Map::class.java.isAssignableFrom(type) -> readMap(reader, String::class.java, Any::class.java, type, path)
        else -> readBean(reader, type, path)
    }
}

internal fun DocumentMapperCore.readParameterized(
    reader: DocumentValueReader,
    type: ParameterizedType,
    path: String,
): Any? {
    val rawType = type.rawType as? Class<*>
        ?: return readValue(reader, type.rawType, null, path)
    val arguments = type.actualTypeArguments
    return when {
        Collection::class.java.isAssignableFrom(rawType) -> {
            val elementType = arguments.firstOrNull() ?: Any::class.java
            readCollection(reader, elementType, rawType, path)
        }

        Map::class.java.isAssignableFrom(rawType) -> {
            val keyType = arguments.getOrNull(0) ?: String::class.java
            val valueType = arguments.getOrNull(1) ?: Any::class.java
            readMap(reader, keyType, valueType, rawType, path)
        }

        else -> deserializeValue(reader.readNode(), type, path)
    }
}

internal fun DocumentMapperCore.readCharacter(reader: DocumentValueReader, path: String): Char {
    val value = reader.readString()
    if (value.length != 1) {
        throw DocumentSerializationException("Expected single character at $path")
    }
    return value[0]
}

internal fun DocumentMapperCore.readNumberValue(reader: DocumentValueReader, type: Class<*>): Any = when (type) {
    Int::class.java, java.lang.Integer::class.java -> reader.readInt()
    Long::class.java, java.lang.Long::class.java -> reader.readLong()
    Double::class.java, java.lang.Double::class.java -> reader.readDouble()
    Byte::class.java, java.lang.Byte::class.java -> {
        val raw = reader.readNumberRaw()
        raw.toByteOrNull() ?: BigDecimal(raw).byteValueExact()
    }

    Short::class.java, java.lang.Short::class.java -> {
        val raw = reader.readNumberRaw()
        raw.toShortOrNull() ?: BigDecimal(raw).shortValueExact()
    }

    Float::class.java, java.lang.Float::class.java -> {
        val raw = reader.readNumberRaw()
        raw.toFloatOrNull() ?: BigDecimal(raw).toFloat()
    }

    BigInteger::class.java -> {
        val raw = reader.readNumberRaw()
        raw.toBigIntegerOrNull() ?: BigDecimal(raw).toBigIntegerExact()
    }

    else -> BigDecimal(reader.readNumberRaw())
}

internal fun DocumentMapperCore.readCollection(
    reader: DocumentValueReader,
    elementType: Type,
    rawType: Class<*>,
    path: String,
): Any {
    val collection = newCollection(rawType)
    reader.beginArray()
    var index = 0
    while (reader.hasNextElement()) {
        collection.add(readValue(reader, elementType, null, "$path[$index]"))
        index++
    }
    reader.endArray()
    return collection
}

internal fun DocumentMapperCore.readMap(
    reader: DocumentValueReader,
    keyType: Type,
    valueType: Type,
    rawType: Class<*>,
    path: String,
): Any {
    val map = newMap(rawType)
    reader.beginObject()
    while (reader.hasNextField()) {
        val fieldName = reader.readFieldName()
        val key = deserializeMapKey(fieldName, keyType, path)
        map[key] = readValue(reader, valueType, null, "$path.$fieldName")
    }
    reader.endObject()
    return map
}

internal fun DocumentMapperCore.readReflectArray(
    reader: DocumentValueReader,
    componentType: Type,
    path: String,
): Any {
    val rawComponentType = rawClass(componentType)
    reader.beginArray()
    val values = ArrayList<Any?>()
    while (reader.hasNextElement()) {
        values.add(readValue(reader, componentType, null, "$path[${values.size}]"))
    }
    reader.endArray()
    val result = ReflectArray.newInstance(rawComponentType, values.size)
    for (index in values.indices) {
        ReflectArray.set(result, index, values[index])
    }
    return result
}

internal fun DocumentMapperCore.readBean(
    reader: DocumentValueReader,
    type: Class<*>,
    path: String,
): Any {
    val creator = beanCreator(type)
    if (creator != null) {
        return readBeanWithCreator(reader, type, creator, path)
    }
    val builder = beanBuilderFor(type)
    if (builder != null) {
        return readBeanWithBuilder(reader, type, builder, path)
    }
    val instance = instantiate(type)
    readBeanFields(reader, instance, type, path)
    return instance
}

/**
 * 从流式读取器读取对象字段并写入已创建的实例。
 *
 * 供无参构造 Bean 与 Builder 填充共用：Builder 也用同一套 setter/字段逻辑填充。
 */
internal fun DocumentMapperCore.readBeanFields(
    reader: DocumentValueReader,
    instance: Any,
    type: Class<*>,
    path: String,
) {
    val metadata = beanMetadata(type)
    val seen = HashSet<String>()
    reader.beginObject()
    while (reader.hasNextField()) {
        val fieldName = reader.readFieldName()
        val accessor = metadata.property(fieldName)
        if (accessor != null && accessor.canWrite) {
            seen.add(fieldName)
            val value = readValue(reader, accessor.valueType, accessor.metadata, "$path.$fieldName")
            accessor.write(instance, value)
        } else {
            if (mapperConfiguration.failOnUnknownFields && fieldName !in metadata.knownFields) {
                throw DocumentSerializationException(
                    "Unknown field '$fieldName' for ${type.name} at $path",
                )
            }
            reader.skipValue()
        }
    }
    reader.endObject()
    applyMissingFields(instance, metadata, seen, path)
}

/**
 * 使用 [com.mingliqiye.document.annotation.DocumentBuilder] 从流式读取器创建实例。
 */
internal fun DocumentMapperCore.readBeanWithBuilder(
    reader: DocumentValueReader,
    type: Class<*>,
    builder: BeanBuilderMetadata,
    path: String,
): Any {
    val builderInstance = newBuilderInstance(builder, path)
    readBeanFields(reader, builderInstance, builder.builderType, path)
    return buildBean(builder, builderInstance, path)
}

/**
 * 使用 [DocumentCreator] 构造器从流式读取器创建实例。
 */
internal fun DocumentMapperCore.readBeanWithCreator(
    reader: DocumentValueReader,
    type: Class<*>,
    creator: BeanCreatorMetadata,
    path: String,
): Any {
    val arguments = creator.newArguments()
    val present = BooleanArray(creator.argumentCount)
    reader.beginObject()
    while (reader.hasNextField()) {
        val fieldName = reader.readFieldName()
        val parameter = creator.parameter(fieldName)
        if (parameter != null) {
            arguments[parameter.index] = readValue(reader, parameter.type, null, "$path.$fieldName")
            present[parameter.index] = true
        } else {
            if (mapperConfiguration.failOnUnknownFields && fieldName !in beanMetadata(type).knownFields) {
                throw DocumentSerializationException(
                    "Unknown field '$fieldName' for ${type.name} at $path",
                )
            }
            reader.skipValue()
        }
    }
    reader.endObject()
    fillMissingCreatorArguments(creator, arguments, present, path)
    return invokeCreator(creator, arguments, path)
}
