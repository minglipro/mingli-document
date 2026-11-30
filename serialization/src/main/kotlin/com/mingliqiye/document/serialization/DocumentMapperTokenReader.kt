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
import java.util.Base64
import java.lang.reflect.Array as ReflectArray

/**
 * [DocumentMapperCore] 的 `DocumentTokenReader` Token 直读路径：
 * 值/对象/集合/Map/数组读取与 Token 版 Bean 构造。
 *
 * 供 `fromTokens`（公开 API）与各格式原生 Token Reader 使用；只含 `internal` 顶层扩展。
 */

internal fun DocumentMapperCore.readTokenValue(
    reader: DocumentTokenReader,
    type: Type,
    property: DocumentProperty?,
    path: DecodePath,
): Any? {
    val token = reader.currentToken
        ?: throw DocumentSerializationException("No current token at $path")
    if (token == DocumentTokenType.NULL) {
        if (type is Class<*> && type.isPrimitive) {
            return nullPrimitiveValue(type, path.toString())
        }
        return null
    }
    val rawType = when (type) {
        is Class<*> -> type
        is ParameterizedType -> type.rawType as? Class<*>
        else -> null
    }
    if (rawType != null) {
        if (propertyDeserializer(property) != null) {
            return deserializeValue(TokenTreeReader.readNode(reader), type, path.toString(), property)
        }
        if (mapperConfiguration.hasSubtypes) {
            mapperConfiguration.subtypeRegistry(rawType)?.let { registry ->
                return deserializePolymorphic(
                    TokenTreeReader.readNode(reader),
                    registry,
                    path.toString(),
                    property,
                )
            }
        }
        if (hasDeserializers && findDeserializer(rawType) != null) {
            return deserializeValue(TokenTreeReader.readNode(reader), type, path.toString(), property)
        }
        val instantiator = objectInstantiator
        if (token == DocumentTokenType.START_OBJECT &&
            instantiator != null &&
            instantiator.canInstantiate(rawType)
        ) {
            if (hasBeanConstruction(rawType)) {
                return readTokenBean(reader, rawType, path)
            }
            val streamed = instantiator.instantiate(
                reader,
                rawType,
                DefaultTokenInstantiationContext(this, path),
            )
            if (streamed != null) {
                return streamed
            }
            return deserializeValue(TokenTreeReader.readNode(reader), type, path.toString(), property)
        }
    }
    return when (type) {
        is Class<*> -> readTokenClass(reader, type, path)
        is ParameterizedType -> readTokenParameterized(reader, type, path)
        is GenericArrayType -> readTokenArray(reader, type.genericComponentType, path)
        is WildcardType -> {
            val bound = type.upperBounds.firstOrNull() ?: Any::class.java
            readTokenValue(reader, bound, property, path)
        }

        is TypeVariable<*> -> {
            val bound = type.bounds.firstOrNull() ?: Any::class.java
            readTokenValue(reader, bound, property, path)
        }

        else -> throw DocumentSerializationException("Unsupported type at $path: $type")
    }
}

internal fun DocumentMapperCore.readTokenClass(reader: DocumentTokenReader, type: Class<*>, path: DecodePath): Any? {
    if (Node::class.java.isAssignableFrom(type) || type == Any::class.java) {
        return TokenTreeReader.readNode(reader)
    }
    return when {
        type == String::class.java || type == CharSequence::class.java -> readTokenString(reader, path)
        type == Char::class.java || type == Character::class.java -> {
            val value = readTokenString(reader, path)
            if (value.length != 1) {
                throw DocumentSerializationException("Expected single character at $path")
            }
            value[0]
        }

        type == Boolean::class.java || type == java.lang.Boolean::class.java -> readTokenBoolean(reader, path)
        type == Byte::class.java || type == java.lang.Byte::class.java -> readTokenNumber(reader, type, path)
        type == Short::class.java || type == java.lang.Short::class.java -> readTokenNumber(reader, type, path)
        type == Int::class.java || type == java.lang.Integer::class.java -> readTokenNumber(reader, type, path)
        type == Long::class.java || type == java.lang.Long::class.java -> readTokenNumber(reader, type, path)
        type == Float::class.java || type == java.lang.Float::class.java -> readTokenNumber(reader, type, path)
        type == Double::class.java || type == java.lang.Double::class.java -> readTokenNumber(reader, type, path)
        type == BigDecimal::class.java -> readTokenNumber(reader, type, path)
        type == BigInteger::class.java -> readTokenNumber(reader, type, path)
        type == ByteArray::class.java -> readTokenBinary(reader, path)
        type.isEnum -> readTokenDocumentEnum(type, reader, path)
        type.isArray -> readTokenArray(reader, type.componentType, path)
        Collection::class.java.isAssignableFrom(type) ->
            readTokenCollection(reader, Any::class.java, type, path)

        Map::class.java.isAssignableFrom(type) ->
            readTokenMap(reader, String::class.java, Any::class.java, type, path)

        else -> readTokenBean(reader, type, path)
    }
}

internal fun DocumentMapperCore.readTokenParameterized(
    reader: DocumentTokenReader,
    type: ParameterizedType,
    path: DecodePath,
): Any? {
    val rawType = type.rawType as? Class<*>
        ?: return readTokenValue(reader, type.rawType, null, path)
    val arguments = type.actualTypeArguments
    return when {
        Collection::class.java.isAssignableFrom(rawType) ->
            readTokenCollection(reader, arguments.firstOrNull() ?: Any::class.java, rawType, path)

        Map::class.java.isAssignableFrom(rawType) ->
            readTokenMap(
                reader,
                arguments.getOrNull(0) ?: String::class.java,
                arguments.getOrNull(1) ?: Any::class.java,
                rawType,
                path,
            )

        else -> deserializeValue(TokenTreeReader.readNode(reader), type, path.toString())
    }
}

internal fun DocumentMapperCore.readTokenString(reader: DocumentTokenReader, path: DecodePath): String = when (reader.currentToken) {
    DocumentTokenType.STRING, DocumentTokenType.NUMBER ->
        reader.textValue ?: throw DocumentSerializationException("Missing string value at $path")

    DocumentTokenType.BOOLEAN ->
        reader.booleanValue?.toString()
            ?: throw DocumentSerializationException("Missing boolean value at $path")

    else -> throw DocumentSerializationException(
        "Expected string at $path but was ${reader.currentToken}",
    )
}

internal fun DocumentMapperCore.readTokenBoolean(reader: DocumentTokenReader, path: DecodePath): Boolean {
    if (reader.currentToken != DocumentTokenType.BOOLEAN) {
        throw DocumentSerializationException("Expected boolean at $path but was ${reader.currentToken}")
    }
    return reader.booleanValue ?: throw DocumentSerializationException("Missing boolean value at $path")
}

internal fun DocumentMapperCore.readTokenNumber(
    reader: DocumentTokenReader,
    type: Class<*>,
    path: DecodePath,
): Any {
    if (reader.currentToken != DocumentTokenType.NUMBER) {
        throw DocumentSerializationException("Expected number at $path but was ${reader.currentToken}")
    }
    return try {
        when (type) {
            Int::class.java, java.lang.Integer::class.java -> reader.intValue()

            Long::class.java, java.lang.Long::class.java -> reader.longValue()

            Double::class.java, java.lang.Double::class.java -> reader.doubleValue()

            BigDecimal::class.java -> reader.decimalValue()

            Byte::class.java, java.lang.Byte::class.java -> {
                val raw = reader.textValue ?: throw DocumentSerializationException("Missing number value at $path")
                raw.toByteOrNull() ?: BigDecimal(raw).byteValueExact()
            }

            Short::class.java, java.lang.Short::class.java -> {
                val raw = reader.textValue ?: throw DocumentSerializationException("Missing number value at $path")
                raw.toShortOrNull() ?: BigDecimal(raw).shortValueExact()
            }

            Float::class.java, java.lang.Float::class.java -> {
                val raw = reader.textValue ?: throw DocumentSerializationException("Missing number value at $path")
                raw.toFloatOrNull() ?: BigDecimal(raw).toFloat()
            }

            BigInteger::class.java -> {
                val raw = reader.textValue ?: throw DocumentSerializationException("Missing number value at $path")
                raw.toBigIntegerOrNull() ?: BigDecimal(raw).toBigIntegerExact()
            }

            else -> reader.decimalValue()
        }
    } catch (e: Exception) {
        throw DocumentSerializationException(
            "Cannot convert number '${reader.textValue}' to ${type.name} at $path",
            e,
        )
    }
}

internal fun DocumentMapperCore.readTokenBinary(reader: DocumentTokenReader, path: DecodePath): ByteArray = when (reader.currentToken) {
    DocumentTokenType.BINARY ->
        reader.binaryValue
            ?: throw DocumentSerializationException("Missing binary value at $path")

    DocumentTokenType.STRING -> Base64.getDecoder().decode(
        reader.textValue ?: throw DocumentSerializationException("Missing binary value at $path"),
    )

    else -> throw DocumentSerializationException("Expected binary at $path but was ${reader.currentToken}")
}

internal fun DocumentMapperCore.readTokenBean(reader: DocumentTokenReader, type: Class<*>, path: DecodePath): Any {
    if (reader.currentToken != DocumentTokenType.START_OBJECT) {
        throw DocumentSerializationException("Expected object at $path but was ${reader.currentToken}")
    }
    val metadata = beanMetadata(type)
    val creator = metadata.creator
    if (creator != null) {
        return readTokenBeanWithCreator(reader, type, creator, path)
    }
    val builder = beanBuilderFor(type)
    if (builder != null) {
        return readTokenBeanWithBuilder(reader, type, builder, path)
    }
    val instance = instantiate(type)
    readTokenBeanFields(reader, instance, type, path)
    return instance
}

/**
 * 从 Token 流读取对象字段并写入已创建的实例。
 *
 * 供无参构造 Bean 与 Builder 填充共用：Builder 也用同一套 setter/字段逻辑填充。
 */
internal fun DocumentMapperCore.readTokenBeanFields(
    reader: DocumentTokenReader,
    instance: Any,
    type: Class<*>,
    path: DecodePath,
) {
    if (reader is DocumentFieldTokenReader && reader.fastFieldNames) {
        readTokenBeanFieldsFast(reader, instance, type, path)
        return
    }
    val metadata = beanMetadata(type)
    val plans = tokenPlans(type, metadata)
    val trackSeen = mapperConfiguration.missingFieldPolicy != MissingFieldPolicy.KEEP_DEFAULT
    val seen: MutableSet<String>? = if (trackSeen) HashSet() else null
    while (true) {
        when (reader.nextToken()) {
            null -> throw DocumentSerializationException("Unexpected end of object at $path")
            DocumentTokenType.END_OBJECT -> break
            DocumentTokenType.FIELD_NAME -> {
                val fieldName = reader.textValue
                    ?: throw DocumentSerializationException("Missing field name at $path")
                val accessor = metadata.property(fieldName)
                reader.nextToken() ?: throw DocumentSerializationException("Unexpected end of object at $path")
                if (accessor != null && accessor.canWrite) {
                    seen?.add(fieldName)
                    val mark = path.mark()
                    path.field(fieldName)
                    val value = plans[accessor]?.let { readTokenSimple(it, reader, path) }
                        ?: readTokenValue(reader, accessor.valueType, accessor.metadata, path)
                    path.truncate(mark)
                    accessor.write(instance, value)
                } else {
                    if (mapperConfiguration.failOnUnknownFields && fieldName !in metadata.knownFields) {
                        throw DocumentSerializationException(
                            "Unknown field '$fieldName' for ${type.name} at $path",
                        )
                    }
                    TokenTreeReader.skipValue(reader)
                }
            }

            else -> throw DocumentSerializationException("Expected field name or end of object at $path")
        }
    }
    if (trackSeen) {
        applyMissingFields(instance, metadata, seen ?: emptySet(), path.toString())
    }
}

private fun DocumentMapperCore.readTokenBeanFieldsFast(
    reader: DocumentFieldTokenReader,
    instance: Any,
    type: Class<*>,
    path: DecodePath,
) {
    val metadata = beanMetadata(type)
    val plans = tokenPlans(type, metadata)
    val trackSeen = mapperConfiguration.missingFieldPolicy != MissingFieldPolicy.KEEP_DEFAULT
    val seen: MutableSet<String>? = if (trackSeen) HashSet() else null
    while (true) {
        val fieldName = reader.nextFieldName() ?: break
        reader.nextToken() ?: throw DocumentSerializationException("Unexpected end of object at $path")
        val accessor = metadata.property(fieldName)
        if (accessor != null && accessor.canWrite) {
            seen?.add(fieldName)
            val mark = path.mark()
            path.field(fieldName)
            val value = plans[accessor]?.let { readTokenSimple(it, reader, path) }
                ?: readTokenValue(reader, accessor.valueType, accessor.metadata, path)
            path.truncate(mark)
            accessor.write(instance, value)
        } else {
            if (mapperConfiguration.failOnUnknownFields && fieldName !in metadata.knownFields) {
                throw DocumentSerializationException(
                    "Unknown field '$fieldName' for ${type.name} at $path",
                )
            }
            TokenTreeReader.skipValue(reader)
        }
    }
    if (trackSeen) {
        applyMissingFields(instance, metadata, seen ?: emptySet(), path.toString())
    }
}

/**
 * 使用 [com.mingliqiye.document.annotation.DocumentBuilder] 从 Token 流创建实例。
 */
internal fun DocumentMapperCore.readTokenBeanWithBuilder(
    reader: DocumentTokenReader,
    type: Class<*>,
    builder: BeanBuilderMetadata,
    path: DecodePath,
): Any {
    val builderInstance = newBuilderInstance(builder, path.toString())
    readTokenBeanFields(reader, builderInstance, builder.builderType, path)
    return buildBean(builder, builderInstance, path.toString())
}

/**
 * 使用 [DocumentCreator] 构造器从 Token 流创建实例。
 */
internal fun DocumentMapperCore.readTokenBeanWithCreator(
    reader: DocumentTokenReader,
    type: Class<*>,
    creator: BeanCreatorMetadata,
    path: DecodePath,
): Any {
    val arguments = creator.newArguments()
    val present = BooleanArray(creator.argumentCount)
    while (true) {
        when (reader.nextToken()) {
            null -> throw DocumentSerializationException("Unexpected end of object at $path")
            DocumentTokenType.END_OBJECT -> break
            DocumentTokenType.FIELD_NAME -> {
                val fieldName = reader.textValue
                    ?: throw DocumentSerializationException("Missing field name at $path")
                val parameter = creator.parameter(fieldName)
                reader.nextToken() ?: throw DocumentSerializationException("Unexpected end of object at $path")
                if (parameter != null) {
                    val mark = path.mark()
                    path.field(fieldName)
                    arguments[parameter.index] = readTokenValue(reader, parameter.type, null, path)
                    path.truncate(mark)
                    present[parameter.index] = true
                } else {
                    if (mapperConfiguration.failOnUnknownFields && fieldName !in beanMetadata(type).knownFields) {
                        throw DocumentSerializationException(
                            "Unknown field '$fieldName' for ${type.name} at $path",
                        )
                    }
                    TokenTreeReader.skipValue(reader)
                }
            }

            else -> throw DocumentSerializationException("Expected field name or end of object at $path")
        }
    }
    fillMissingCreatorArguments(creator, arguments, present, path.toString())
    return invokeCreator(creator, arguments, path.toString())
}

internal fun DocumentMapperCore.readTokenCollection(
    reader: DocumentTokenReader,
    elementType: Type,
    rawType: Class<*>,
    path: DecodePath,
): Any {
    if (reader.currentToken != DocumentTokenType.START_ARRAY) {
        throw DocumentSerializationException("Expected array at $path but was ${reader.currentToken}")
    }
    val collection = newCollection(rawType)
    var index = 0
    while (true) {
        when (reader.nextToken()) {
            null -> throw DocumentSerializationException("Unexpected end of array at $path")
            DocumentTokenType.END_ARRAY -> return collection
            else -> {
                val mark = path.mark()
                path.index(index)
                collection.add(readTokenValue(reader, elementType, null, path))
                path.truncate(mark)
                index++
            }
        }
    }
}

internal fun DocumentMapperCore.readTokenMap(
    reader: DocumentTokenReader,
    keyType: Type,
    valueType: Type,
    rawType: Class<*>,
    path: DecodePath,
): Any {
    if (reader.currentToken != DocumentTokenType.START_OBJECT) {
        throw DocumentSerializationException("Expected object at $path but was ${reader.currentToken}")
    }
    val map = newMap(rawType)
    while (true) {
        when (reader.nextToken()) {
            null -> throw DocumentSerializationException("Unexpected end of object at $path")
            DocumentTokenType.END_OBJECT -> return map
            DocumentTokenType.FIELD_NAME -> {
                val key = deserializeMapKey(
                    reader.textValue ?: throw DocumentSerializationException("Missing field name at $path"),
                    keyType,
                    path.toString(),
                )
                reader.nextToken() ?: throw DocumentSerializationException("Unexpected end of object at $path")
                val mark = path.mark()
                path.field(key.toString())
                map[key] = readTokenValue(reader, valueType, null, path)
                path.truncate(mark)
            }

            else -> throw DocumentSerializationException("Expected field name or end of object at $path")
        }
    }
}

internal fun DocumentMapperCore.readTokenArray(
    reader: DocumentTokenReader,
    componentType: Type,
    path: DecodePath,
): Any {
    if (reader.currentToken != DocumentTokenType.START_ARRAY) {
        throw DocumentSerializationException("Expected array at $path but was ${reader.currentToken}")
    }
    val values = ArrayList<Any?>()
    while (true) {
        when (reader.nextToken()) {
            null -> throw DocumentSerializationException("Unexpected end of array at $path")
            DocumentTokenType.END_ARRAY -> {
                val componentClass = rawClass(componentType)
                val result = ReflectArray.newInstance(componentClass, values.size)
                for (index in values.indices) {
                    ReflectArray.set(result, index, values[index])
                }
                return result
            }

            else -> {
                val mark = path.mark()
                path.index(values.size)
                values.add(readTokenValue(reader, componentType, null, path))
                path.truncate(mark)
            }
        }
    }
}

internal fun DocumentMapperCore.tokenPlans(
    type: Class<*>,
    metadata: BeanMetadata,
): Map<BeanPropertyAccessor, BeanTokenPropertyPlan> = tokenPropertyPlanCache.computeIfAbsent(type) {
    val plans = HashMap<BeanPropertyAccessor, BeanTokenPropertyPlan>()
    for (accessor in metadata.properties) {
        if (!accessor.canWrite) {
            continue
        }
        val rawType = rawClassOrNull(accessor.valueType) ?: continue
        val plan = tokenPropertyPlan(accessor, rawType) ?: continue
        plans[accessor] = plan
    }
    plans
}

private fun DocumentMapperCore.tokenPropertyPlan(
    accessor: BeanPropertyAccessor,
    rawType: Class<*>,
): BeanTokenPropertyPlan? {
    if (propertyDeserializer(accessor.metadata) != null) {
        return null
    }
    if (mapperConfiguration.hasSubtypes) {
        return null
    }
    if (hasDeserializers && findDeserializer(rawType) != null) {
        return null
    }
    if (objectInstantiator?.canInstantiate(rawType) == true) {
        return null
    }
    val kind = when (rawType) {
        String::class.java, CharSequence::class.java -> TokenValueKind.STRING
        Boolean::class.javaObjectType, Boolean::class.javaPrimitiveType -> TokenValueKind.BOOLEAN
        Byte::class.javaObjectType, Byte::class.javaPrimitiveType,
        Short::class.javaObjectType, Short::class.javaPrimitiveType,
        Int::class.javaObjectType, Int::class.javaPrimitiveType,
        Long::class.javaObjectType, Long::class.javaPrimitiveType,
        Float::class.javaObjectType, Float::class.javaPrimitiveType,
        Double::class.javaObjectType, Double::class.javaPrimitiveType,
        BigDecimal::class.java, BigInteger::class.java,
        -> TokenValueKind.NUMBER

        ByteArray::class.java -> TokenValueKind.BINARY
        else -> when {
            rawType.isEnum -> TokenValueKind.ENUM
            Collection::class.java.isAssignableFrom(rawType) -> TokenValueKind.COLLECTION
            Map::class.java.isAssignableFrom(rawType) -> return null
            rawType.isArray -> return null
            !rawType.isInterface && !java.lang.reflect.Modifier.isAbstract(rawType.modifiers) -> TokenValueKind.BEAN
            else -> return null
        }
    }
    val elementType = if (kind == TokenValueKind.COLLECTION) {
        (accessor.valueType as? ParameterizedType)?.actualTypeArguments?.getOrNull(0) ?: Any::class.java
    } else {
        null
    }
    return BeanTokenPropertyPlan(accessor, rawType, kind, elementType)
}

private fun DocumentMapperCore.readTokenSimple(
    plan: BeanTokenPropertyPlan,
    reader: DocumentTokenReader,
    path: DecodePath,
): Any? {
    if (reader.currentToken == DocumentTokenType.NULL) {
        return if (plan.rawType.isPrimitive) {
            nullPrimitiveValue(plan.rawType, path.toString())
        } else {
            null
        }
    }
    return when (plan.kind) {
        TokenValueKind.STRING -> readTokenString(reader, path)
        TokenValueKind.BOOLEAN -> readTokenBoolean(reader, path)
        TokenValueKind.NUMBER -> readTokenNumber(reader, plan.rawType, path)
        TokenValueKind.BINARY -> readTokenBinary(reader, path)
        TokenValueKind.ENUM -> readTokenDocumentEnum(plan.rawType, reader, path)
        TokenValueKind.COLLECTION -> readTokenCollection(reader, plan.elementType ?: Any::class.java, plan.rawType, path)
        TokenValueKind.BEAN -> readTokenBean(reader, plan.rawType, path)
    }
}

internal fun DocumentMapperCore.readTokenDocumentEnum(type: Class<*>, reader: DocumentTokenReader, path: DecodePath): Any? {
    val valueType = documentEnumValueType(type) ?: return enumValue(type, readTokenString(reader, path), path.toString())
    val value = readTokenValue(reader, valueType, null, path)
    return documentEnumValue(type, value, path.toString())
}
