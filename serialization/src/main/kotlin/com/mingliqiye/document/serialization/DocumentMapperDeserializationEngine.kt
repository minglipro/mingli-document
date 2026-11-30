package com.mingliqiye.document.serialization

import com.mingliqiye.document.annotation.DocumentCreator
import com.mingliqiye.document.core.Node
import com.mingliqiye.document.core.NullNode
import com.mingliqiye.document.core.NumberNode
import com.mingliqiye.document.core.ObjectNode
import com.mingliqiye.document.serialization.exception.DocumentSerializationException
import java.lang.reflect.GenericArrayType
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type
import java.lang.reflect.TypeVariable
import java.lang.reflect.WildcardType
import java.math.BigDecimal
import java.math.BigInteger
import java.util.LinkedHashMap
import java.lang.reflect.Array as ReflectArray

/**
 * [DocumentMapperCore] 的 Node 反序列化引擎：值分派、Bean 构造（无参/Builder/
 * `@DocumentCreator`/record canonical）、缺失字段策略与构造参数填充。
 *
 * 本文件只承载 `internal` 顶层扩展；运行时行为、异常信息与拆分前一致。
 */

internal fun DocumentMapperCore.applyMissingFields(
    instance: Any,
    metadata: BeanMetadata,
    seen: Set<String>,
    path: String,
) {
    val policy = mapperConfiguration.missingFieldPolicy
    if (policy == MissingFieldPolicy.KEEP_DEFAULT) {
        return
    }
    for (accessor in metadata.properties) {
        if (!accessor.canWrite) {
            continue
        }
        val fieldName = accessor.metadata.documentName
        if (fieldName in seen) {
            continue
        }
        if (policy == MissingFieldPolicy.FAIL) {
            throw DocumentSerializationException(
                "Missing field '$fieldName' at $path",
            )
        }
        val rawType = try {
            rawClass(accessor.valueType)
        } catch (_: Exception) {
            null
        }
        if (rawType?.isPrimitive == true) {
            continue
        }
        accessor.write(instance, missingValue(policy, rawType))
    }
}

internal fun DocumentMapperCore.missingValue(policy: MissingFieldPolicy, rawType: Class<*>?): Any? = when (policy) {
    MissingFieldPolicy.SET_EMPTY -> when {
        rawType == null -> null
        rawType == String::class.java || rawType == CharSequence::class.java -> ""
        Collection::class.java.isAssignableFrom(rawType) -> newCollection(rawType)
        Map::class.java.isAssignableFrom(rawType) -> newMap(rawType)
        rawType.isArray -> ReflectArray.newInstance(rawType.componentType, 0)
        else -> null
    }

    else -> null
}

/**
 * 为构造器注入中没有出现在文档里的参数填充默认值。
 *
 * 构造器没有 Java 字段的"原始默认值"概念：引用类型参数在
 * [MissingFieldPolicy.KEEP_DEFAULT] / [MissingFieldPolicy.SET_NULL] 下传 `null`，
 * 基本类型参数传 Java 默认值；[MissingFieldPolicy.SET_EMPTY] 额外对
 * String/集合/Map/数组传空值；[MissingFieldPolicy.FAIL] 抛异常。
 *
 * 被 `@DocumentIgnore` 标记的 record 组件不参与文档匹配，始终传 Java 默认值，
 * 不受 [MissingFieldPolicy.FAIL] 影响。
 */
internal fun DocumentMapperCore.fillMissingCreatorArguments(
    creator: BeanCreatorMetadata,
    arguments: Array<Any?>,
    present: BooleanArray,
    path: String,
) {
    for (parameter in creator.parameters) {
        if (present[parameter.index]) {
            continue
        }
        arguments[parameter.index] = if (parameter.ignored) {
            ignoredCreatorValue(parameter)
        } else {
            missingCreatorValue(parameter, path)
        }
    }
}

/** 被忽略的构造参数使用 Java 默认值（引用类型 `null`，基本类型 0/false）。 */
internal fun DocumentMapperCore.ignoredCreatorValue(parameter: BeanCreatorParameter): Any? {
    val rawType = rawClassOrNull(parameter.type)
    return if (rawType?.isPrimitive == true) primitiveDefault(rawType) else null
}

internal fun DocumentMapperCore.missingCreatorValue(parameter: BeanCreatorParameter, path: String): Any? {
    val policy = mapperConfiguration.missingFieldPolicy
    if (policy == MissingFieldPolicy.FAIL) {
        throw DocumentSerializationException("Missing field '${parameter.documentName}' at $path")
    }
    val rawType = rawClassOrNull(parameter.type)
    val value = if (policy == MissingFieldPolicy.SET_EMPTY) missingValue(policy, rawType) else null
    if (value == null && rawType?.isPrimitive == true) {
        return primitiveDefault(rawType)
    }
    return value
}

/**
 * 通过 [DocumentCreator] 构造器创建实例。
 */
internal fun DocumentMapperCore.invokeCreator(creator: BeanCreatorMetadata, arguments: Array<Any?>, path: String): Any = try {
    creator.constructor.newInstance(*arguments)
} catch (e: InvocationTargetException) {
    throw DocumentSerializationException(
        "Constructor of ${creator.ownerType.name} threw an exception at $path",
        e.targetException,
    )
} catch (e: ReflectiveOperationException) {
    throw DocumentSerializationException(
        "Cannot invoke @DocumentCreator constructor of ${creator.ownerType.name} at $path",
        e,
    )
}

internal fun DocumentMapperCore.deserializeValue(
    node: Node,
    type: Type,
    path: String,
    property: DocumentProperty? = null,
    polymorphic: Boolean = true,
): Any? {
    if (node is NullNode) {
        if (type is Class<*> && type.isPrimitive) {
            return nullPrimitiveValue(type, path)
        }
        return null
    }
    val propertyDeserializer = propertyDeserializer(property)
    if (propertyDeserializer != null) {
        return deserializeWithDeserializer(propertyDeserializer, node, property, path)
    }
    val rawType = when (type) {
        is Class<*> -> type
        is ParameterizedType -> type.rawType as? Class<*>
        else -> null
    }
    if (rawType != null) {
        if (polymorphic && mapperConfiguration.hasSubtypes) {
            mapperConfiguration.subtypeRegistry(rawType)?.let { registry ->
                return deserializePolymorphic(node, registry, path, property)
            }
        }
        val deserializer = findDeserializer(rawType)
        if (deserializer != null) {
            return deserializeWithDeserializer(deserializer, node, property, path)
        }
    }
    return when (type) {
        is Class<*> -> deserializeClass(node, type, path)
        is ParameterizedType -> deserializeParameterized(node, type, path)
        is GenericArrayType -> deserializeArray(node, type.genericComponentType, path)
        is WildcardType -> {
            val upperBound = type.upperBounds.firstOrNull() ?: Any::class.java
            deserializeValue(node, upperBound, path, property)
        }

        is TypeVariable<*> -> {
            val bound = type.bounds.firstOrNull() ?: Any::class.java
            deserializeValue(node, bound, path, property)
        }

        else -> throw DocumentSerializationException("Unsupported type at $path: $type")
    }
}

/**
 * 按类型属性解析具体子类，并以子类为目标类型重新反序列化。
 *
 * 子类路径屏蔽多态解析，避免注册表出现继承关系时无限递归；字段级反序列化器
 * 已在调用前处理，全局子类反序列化器仍然生效。
 */
internal fun DocumentMapperCore.deserializePolymorphic(
    node: Node,
    registry: SubtypeRegistry,
    path: String,
    property: DocumentProperty?,
): Any? {
    if (!node.isObject) {
        throw DocumentSerializationException(
            "Expected object node for polymorphic base ${registry.baseClass.name} at $path " +
                "but was ${node.type}",
        )
    }
    val objectNode = node.asObject()
    val typeNode = objectNode[registry.typeProperty]
        ?: throw DocumentSerializationException(
            "Missing polymorphic type property '${registry.typeProperty}' for base " +
                "${registry.baseClass.name} at $path",
        )
    if (!typeNode.isString) {
        throw DocumentSerializationException(
            "Polymorphic type property '${registry.typeProperty}' for base " +
                "${registry.baseClass.name} must be a string at $path but was ${typeNode.type}",
        )
    }
    val typeName = typeNode.asString()
    val subtypeClass = registry.subtypeClass(typeName)
        ?: throw DocumentSerializationException(
            "Unknown polymorphic type name '$typeName' for type property " +
                "'${registry.typeProperty}' of base ${registry.baseClass.name} at $path; " +
                "registered names: ${registry.typeNames.joinToString()}",
        )
    val fields = LinkedHashMap<String, Node>(objectNode.size)
    for ((key, value) in objectNode.asMap()) {
        if (key != registry.typeProperty) {
            fields[key] = value
        }
    }
    return deserializeValue(
        ObjectNode.from(fields),
        subtypeClass,
        path,
        property,
        polymorphic = false,
    )
}

internal fun DocumentMapperCore.deserializeClass(node: Node, type: Class<*>, path: String): Any? {
    if (Node::class.java.isAssignableFrom(type)) {
        return node
    }
    if (type == Any::class.java) {
        return node
    }
    return when {
        type == ByteArray::class.java -> binaryValue(node, path)
        type == String::class.java || type == CharSequence::class.java -> node.asString()
        type == Char::class.java || type == Character::class.java -> {
            val value = node.asString()
            if (value.length != 1) {
                throw DocumentSerializationException("Expected single character at $path")
            }
            value[0]
        }

        type == Boolean::class.java || type == java.lang.Boolean::class.java -> node.asBoolean()
        type == Byte::class.java || type == java.lang.Byte::class.java -> requireNumber(node, path).toByte()
        type == Short::class.java || type == java.lang.Short::class.java -> requireNumber(node, path).toShort()
        type == Int::class.java || type == java.lang.Integer::class.java -> requireNumber(node, path).toInt()
        type == Long::class.java || type == java.lang.Long::class.java -> requireNumber(node, path).toLong()
        type == Float::class.java || type == java.lang.Float::class.java -> requireNumber(node, path).toFloat()
        type == Double::class.java || type == java.lang.Double::class.java -> requireNumber(node, path).toDouble()
        type == BigDecimal::class.java -> requireNumber(node, path).value
        type == BigInteger::class.java -> requireNumber(node, path).toBigInteger()
        type == Number::class.java -> requireNumber(node, path).value
        type.isEnum -> readDocumentEnum(type, node, path)
        type.isArray -> deserializeArray(node, type.componentType, path)
        Collection::class.java.isAssignableFrom(type) -> {
            val objectArray = node.asArray()
            val collection = newCollection(type)
            for (index in 0 until objectArray.size) {
                collection.add(
                    deserializeValue(objectArray[index], Any::class.java, "$path[$index]"),
                )
            }
            collection
        }

        Map::class.java.isAssignableFrom(type) -> {
            val objectNode = node.asObject()
            val map = newMap(type)
            for ((key, value) in objectNode.asMap()) {
                map[key] = deserializeValue(value, Any::class.java, "$path.$key")
            }
            map
        }

        else -> deserializeBean(node, type, path)
    }
}

internal fun DocumentMapperCore.deserializeParameterized(
    node: Node,
    type: ParameterizedType,
    path: String,
): Any? {
    val rawType = type.rawType as? Class<*>
        ?: return deserializeValue(node, type.rawType, path)
    val actualArguments = type.actualTypeArguments
    return when {
        Collection::class.java.isAssignableFrom(rawType) -> {
            val elementType = actualArguments.firstOrNull() ?: Any::class.java
            val arrayNode = node.asArray()
            val collection = newCollection(rawType)
            for (index in 0 until arrayNode.size) {
                collection.add(
                    deserializeValue(arrayNode[index], elementType, "$path[$index]"),
                )
            }
            collection
        }

        Map::class.java.isAssignableFrom(rawType) -> {
            val keyType = actualArguments.getOrNull(0) ?: String::class.java
            val valueType = actualArguments.getOrNull(1) ?: Any::class.java
            val objectNode = node.asObject()
            val map = newMap(rawType)
            for ((key, value) in objectNode.asMap()) {
                val mapKey = deserializeMapKey(key, keyType, path)
                map[mapKey] = deserializeValue(value, valueType, "$path.$key")
            }
            map
        }

        else -> deserializeValue(node, rawType, path)
    }
}

internal fun DocumentMapperCore.deserializeMapKey(key: String, type: Type, path: String): Any? {
    if (type !is Class<*>) {
        throw DocumentSerializationException("Unsupported map key type at $path: $type")
    }
    return when {
        type == String::class.java || type == CharSequence::class.java -> key
        type.isEnum -> documentEnumValueFromText(type, key, path)
        type == Boolean::class.java || type == java.lang.Boolean::class.java -> key.toBoolean()
        type == Byte::class.java || type == java.lang.Byte::class.java -> key.toByte()
        type == Short::class.java || type == java.lang.Short::class.java -> key.toShort()
        type == Int::class.java || type == java.lang.Integer::class.java -> key.toInt()
        type == Long::class.java || type == java.lang.Long::class.java -> key.toLong()
        type == Float::class.java || type == java.lang.Float::class.java -> key.toFloat()
        type == Double::class.java || type == java.lang.Double::class.java -> key.toDouble()
        type == BigDecimal::class.java -> BigDecimal(key)
        type == BigInteger::class.java -> BigInteger(key)
        else -> throw DocumentSerializationException("Unsupported map key type at $path: $type")
    }
}

internal fun DocumentMapperCore.deserializeArray(node: Node, componentType: Type, path: String): Any {
    val arrayNode = node.asArray()
    val rawComponentType = rawClass(componentType)
    val result = ReflectArray.newInstance(rawComponentType, arrayNode.size)
    for (index in 0 until arrayNode.size) {
        ReflectArray.set(
            result,
            index,
            deserializeValue(arrayNode[index], componentType, "$path[$index]"),
        )
    }
    return result
}

internal fun DocumentMapperCore.deserializeBean(node: Node, type: Class<*>, path: String): Any {
    if (!node.isObject) {
        throw DocumentSerializationException("Expected object node at $path")
    }
    val objectNode = node.asObject()
    val metadata = beanMetadata(type)
    val creator = metadata.creator
    if (creator != null) {
        return deserializeBeanWithCreator(objectNode, type, creator, path)
    }
    val builder = beanBuilderFor(type)
    if (builder != null) {
        return deserializeBeanWithBuilder(objectNode, type, builder, path)
    }
    val customInstance = objectInstantiator?.instantiate(
        type,
        objectNode,
        DefaultInstantiationContext(this, path),
    )
    if (customInstance != null) {
        if (!type.isInstance(customInstance)) {
            throw DocumentSerializationException(
                "ObjectInstantiator returned ${customInstance.javaClass.name} for ${type.name}",
            )
        }
        return customInstance
    }
    val instance = instantiate(type)
    fillBeanInstance(instance, type, objectNode, path)
    return instance
}

/**
 * 用对象节点填充已创建的实例。
 *
 * 供无参构造 Bean 与 Builder 填充共用：Builder 也用同一套 setter/字段逻辑填充。
 */
internal fun DocumentMapperCore.fillBeanInstance(
    instance: Any,
    type: Class<*>,
    objectNode: ObjectNode,
    path: String,
) {
    val metadata = beanMetadata(type)
    if (mapperConfiguration.failOnUnknownFields) {
        for (key in objectNode.keys) {
            if (key !in metadata.knownFields) {
                throw DocumentSerializationException(
                    "Unknown field '$key' for ${type.name} at $path",
                )
            }
        }
    }
    val seen = HashSet<String>()

    for (accessor in metadata.properties) {
        if (!accessor.canWrite) {
            continue
        }
        val propertyMetadata = accessor.metadata
        val valueNode = objectNode[propertyMetadata.documentName] ?: continue
        seen.add(propertyMetadata.documentName)
        accessor.write(
            instance,
            deserializeValue(
                valueNode,
                accessor.valueType,
                "$path.${propertyMetadata.name}",
                propertyMetadata,
            ),
        )
    }
    applyMissingFields(instance, metadata, seen, path)
}

/**
 * 使用 [com.mingliqiye.document.annotation.DocumentBuilder] 从对象节点创建实例。
 */
internal fun DocumentMapperCore.deserializeBeanWithBuilder(
    objectNode: ObjectNode,
    type: Class<*>,
    builder: BeanBuilderMetadata,
    path: String,
): Any {
    val builderInstance = newBuilderInstance(builder, path)
    fillBeanInstance(builderInstance, builder.builderType, objectNode, path)
    return buildBean(builder, builderInstance, path)
}

/**
 * 使用 [DocumentCreator] 构造器从对象节点创建实例。
 *
 * 只读属性（没有 setter、也不是构造参数）在文档中出现时直接跳过而不是
 * 按未知字段报错；`@DocumentIgnore` 属性同理。
 */
internal fun DocumentMapperCore.deserializeBeanWithCreator(
    objectNode: ObjectNode,
    type: Class<*>,
    creator: BeanCreatorMetadata,
    path: String,
): Any {
    if (mapperConfiguration.failOnUnknownFields) {
        val readOnlyFields = beanMetadata(type).knownFields
        for (key in objectNode.keys) {
            if (key !in creator.documentNames && key !in readOnlyFields) {
                throw DocumentSerializationException("Unknown field '$key' for ${type.name} at $path")
            }
        }
    }
    val arguments = creator.newArguments()
    val present = BooleanArray(creator.argumentCount)
    for (parameter in creator.parameters) {
        val valueNode = objectNode[parameter.documentName] ?: continue
        arguments[parameter.index] = deserializeValue(
            valueNode,
            parameter.type,
            "$path.${parameter.documentName}",
            null,
        )
        present[parameter.index] = true
    }
    fillMissingCreatorArguments(creator, arguments, present, path)
    return invokeCreator(creator, arguments, path)
}

internal fun DocumentMapperCore.requireNumber(node: Node, path: String): NumberNode = node.asNumberOrNull()
    ?: throw DocumentSerializationException("Expected number node at $path")
