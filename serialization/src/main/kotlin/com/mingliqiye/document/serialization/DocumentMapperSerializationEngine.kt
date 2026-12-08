package com.mingliqiye.document.serialization

import com.mingliqiye.document.annotation.DocumentInclude
import com.mingliqiye.document.annotation.DocumentIncludePolicy
import com.mingliqiye.document.contract.DocumentEnum
import com.mingliqiye.document.core.ArrayNode
import com.mingliqiye.document.core.BinaryNode
import com.mingliqiye.document.core.BooleanNode
import com.mingliqiye.document.core.Node
import com.mingliqiye.document.core.NullNode
import com.mingliqiye.document.core.NumberNode
import com.mingliqiye.document.core.ObjectNode
import com.mingliqiye.document.core.StringNode
import com.mingliqiye.document.serialization.exception.DocumentSerializationException
import java.lang.reflect.GenericArrayType
import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type
import java.lang.reflect.TypeVariable
import java.lang.reflect.WildcardType
import java.math.BigDecimal
import java.math.BigInteger
import java.nio.file.Path
import java.util.IdentityHashMap
import java.util.LinkedHashMap
import java.lang.reflect.Array as ReflectArray

/**
 * [DocumentMapperCore] 的 Node 序列化引擎：值分派、Bean/集合/Map/数组写出、
 * 多态类型写出、数字序列化与 `@DocumentInclude` 写出策略。
 *
 * 本文件只承载 `internal` 顶层扩展；运行时行为、写出顺序与拆分前一致。
 */

internal fun DocumentMapperCore.serializeValue(
    value: Any?,
    seen: IdentityHashMap<Any, Boolean>,
    depth: Int,
    property: DocumentProperty? = null,
    path: String = "$",
    declaredType: Type? = property?.type,
    polymorphic: Boolean = true,
    pointer: String = "",
    references: IdentityReferenceTracker? = null,
): Node {
    if (depth > MAX_SERIALIZATION_DEPTH) {
        throw DocumentSerializationException("Maximum serialization depth exceeded")
    }
    if (references != null && value != null && value !is Node) {
        references.pointerOf(value)?.let { firstPointer ->
            return JsonReference.referenceNode(firstPointer)
        }
    }
    if (value != null && value !is Node) {
        propertySerializer(property)?.let { serializer ->
            return serializeWithSerializer(serializer, value, property, path)
        }
        if (polymorphic && mapperConfiguration.hasSubtypes) {
            polymorphicRegistry(declaredType, value.javaClass)?.let { registry ->
                return serializePolymorphic(
                    value,
                    registry,
                    declaredType,
                    seen,
                    depth,
                    property,
                    path,
                    pointer,
                    references,
                )
            }
        }
        val serializer = findSerializer(property?.getRawType() ?: value.javaClass)
            ?: findSerializer(value.javaClass)
        if (serializer != null) {
            return serializeWithSerializer(serializer, value, property, path)
        }
    }
    return when (value) {
        null -> NullNode.INSTANCE
        is Node -> value
        is ByteArray -> BinaryNode.of(value)
        is CharSequence -> StringNode.of(value.toString())
        is Char -> StringNode.of(value.toString())
        is Boolean -> BooleanNode.of(value)
        is Number -> serializeNumber(value)
        is Enum<*> -> {
            if (value is DocumentEnum<*>) {
                val enumValue = value.getEnumValue()
                if (enumValue == null) {
                    NullNode.INSTANCE
                } else {
                    serializeValue(
                        enumValue,
                        seen,
                        depth + 1,
                        null,
                        path,
                        documentEnumValueType(value.javaClass),
                        polymorphic = false,
                        pointer,
                        references,
                    )
                }
            } else {
                StringNode.of(value.name)
            }
        }
        // Path 是 Iterable，必须在集合分支之前按标量写出，否则会迭代出 Path 元素并无限递归。
        is Path -> StringNode.of(value.toString())
        is Map<*, *> -> serializeMap(value, seen, depth, declaredType, path, pointer, references)
        is Iterable<*> -> serializeIterable(value, seen, depth, declaredType, path, pointer, references)
        is Array<*> -> serializeArray(value, seen, depth, declaredType, path, pointer, references)
        else -> {
            val type = value.javaClass
            if (type.isArray) {
                serializeReflectArray(value, seen, depth, declaredType, path, pointer, references)
            } else if (isJdkScalarType(type)) {
                StringNode.of(value.toString())
            } else {
                serializeBean(value, seen, depth, path, pointer, references)
            }
        }
    }
}

/**
 * 解析声明类型对应的多态注册表。
 *
 * 有声明类型时只匹配该类型本身（声明为具体子类不会回退到父类注册）；
 * 没有声明类型（顶层对象、原始集合元素）时按实际类型从注册表中反查。
 */
internal fun DocumentMapperCore.polymorphicRegistry(declaredType: Type?, actualClass: Class<*>): SubtypeRegistry? {
    val declaredRawType = rawClassOrNull(declaredType)
    if (declaredRawType != null) {
        return mapperConfiguration.subtypeRegistry(declaredRawType)
    }
    return registryForValue(actualClass)
}

internal fun DocumentMapperCore.registryForValue(actualClass: Class<*>): SubtypeRegistry? {
    val candidates = mapperConfiguration.subtypeRegistries().filter {
        it.baseClass.isAssignableFrom(actualClass) && it.typeName(actualClass) != null
    }
    if (candidates.isEmpty()) {
        return null
    }
    if (candidates.size == 1) {
        return candidates.first()
    }
    val mostSpecific = candidates.firstOrNull { candidate ->
        candidates.all { other ->
            other === candidate || other.baseClass.isAssignableFrom(candidate.baseClass)
        }
    }
    return mostSpecific ?: throw DocumentSerializationException(
        "Ambiguous polymorphic bases for ${actualClass.name}: " +
            candidates.joinToString { it.baseClass.name },
    )
}

internal fun DocumentMapperCore.serializePolymorphic(
    value: Any,
    registry: SubtypeRegistry,
    declaredType: Type?,
    seen: IdentityHashMap<Any, Boolean>,
    depth: Int,
    property: DocumentProperty?,
    path: String,
    pointer: String = "",
    references: IdentityReferenceTracker? = null,
): Node {
    val typeName = registry.typeName(value.javaClass)
        ?: throw DocumentSerializationException(
            "No subtype registered for ${value.javaClass.name} under polymorphic base " +
                "${registry.baseClass.name} at $path",
        )
    val payload = serializeValue(
        value,
        seen,
        depth,
        property,
        path,
        declaredType = value.javaClass,
        polymorphic = false,
        pointer = pointer,
        references = references,
    )
    if (payload !is ObjectNode) {
        throw DocumentSerializationException(
            "Polymorphic subtype ${value.javaClass.name} must serialize to an object at $path " +
                "but was ${payload.type}",
        )
    }
    if (payload.containsKey(registry.typeProperty)) {
        throw DocumentSerializationException(
            "Field '${registry.typeProperty}' of ${value.javaClass.name} conflicts with " +
                "the polymorphic type property at $path",
        )
    }
    val fields = LinkedHashMap<String, Node>(payload.size + 1)
    fields[registry.typeProperty] = StringNode.of(typeName)
    for ((key, node) in payload.asMap()) {
        fields[key] = node
    }
    return ObjectNode.from(fields)
}

internal fun DocumentMapperCore.elementType(declaredType: Type?): Type? = when (declaredType) {
    is ParameterizedType -> declaredType.actualTypeArguments.firstOrNull()
    is GenericArrayType -> declaredType.genericComponentType
    is Class<*> -> if (declaredType.isArray) declaredType.componentType else null
    is WildcardType -> elementType(declaredType.upperBounds.firstOrNull())
    is TypeVariable<*> -> elementType(declaredType.bounds.firstOrNull())
    else -> null
}

internal fun DocumentMapperCore.mapValueType(declaredType: Type?): Type? = when (declaredType) {
    is ParameterizedType -> declaredType.actualTypeArguments.getOrNull(1)
    is WildcardType -> mapValueType(declaredType.upperBounds.firstOrNull())
    is TypeVariable<*> -> mapValueType(declaredType.bounds.firstOrNull())
    else -> null
}

internal fun DocumentMapperCore.serializeNumber(value: Number): Node = when (value) {
    is BigDecimal -> NumberNode.of(value)
    is BigInteger -> NumberNode.of(value)
    is Double -> {
        require(value.isFinite()) { "NaN and Infinity cannot be serialized" }
        NumberNode.of(value)
    }

    is Float -> {
        require(value.isFinite()) { "NaN and Infinity cannot be serialized" }
        NumberNode.of(value)
    }

    else -> NumberNode.ofRaw(value.toString())
}

internal fun DocumentMapperCore.serializeNumberRaw(value: Number): String = when (value) {
    is BigDecimal -> value.toPlainString()
    is BigInteger -> value.toString()
    is Double -> {
        require(value.isFinite()) { "NaN and Infinity cannot be serialized" }
        value.toString()
    }

    is Float -> {
        require(value.isFinite()) { "NaN and Infinity cannot be serialized" }
        value.toString()
    }

    else -> value.toString()
}

internal fun DocumentMapperCore.serializeMap(
    map: Map<*, *>,
    seen: IdentityHashMap<Any, Boolean>,
    depth: Int,
    declaredType: Type?,
    path: String,
    pointer: String,
    references: IdentityReferenceTracker?,
): Node {
    references?.register(map, pointer)
    return withCycleCheck(map, seen) {
        val valueType = mapValueType(declaredType)
        val fields = LinkedHashMap<String, Node>(map.size)
        for ((key, value) in map) {
            val fieldName = if (key is DocumentEnum<*>) {
                key.getEnumValue()?.toString() ?: "null"
            } else {
                key?.toString() ?: "null"
            }
            fields[fieldName] = serializeValue(
                value,
                seen,
                depth + 1,
                null,
                "$path.$fieldName",
                valueType,
                pointer = JsonReference.fieldPointer(pointer, fieldName),
                references = references,
            )
        }
        ObjectNode.from(fields)
    }
}

internal fun DocumentMapperCore.serializeIterable(
    iterable: Iterable<*>,
    seen: IdentityHashMap<Any, Boolean>,
    depth: Int,
    declaredType: Type?,
    path: String,
    pointer: String,
    references: IdentityReferenceTracker?,
): Node {
    references?.register(iterable, pointer)
    return withCycleCheck(iterable, seen) {
        val elementType = elementType(declaredType)
        val elements = ArrayList<Node>()
        var index = 0
        for (element in iterable) {
            elements.add(
                serializeValue(
                    element,
                    seen,
                    depth + 1,
                    null,
                    "$path[$index]",
                    elementType,
                    pointer = JsonReference.indexPointer(pointer, index),
                    references = references,
                ),
            )
            index++
        }
        ArrayNode.from(elements)
    }
}

internal fun DocumentMapperCore.serializeArray(
    array: Array<*>,
    seen: IdentityHashMap<Any, Boolean>,
    depth: Int,
    declaredType: Type?,
    path: String,
    pointer: String,
    references: IdentityReferenceTracker?,
): Node {
    references?.register(array, pointer)
    return withCycleCheck(array, seen) {
        val componentType = elementType(declaredType) ?: array.javaClass.componentType
        val elements = ArrayList<Node>(array.size)
        var index = 0
        for (element in array) {
            elements.add(
                serializeValue(
                    element,
                    seen,
                    depth + 1,
                    null,
                    "$path[$index]",
                    componentType,
                    pointer = JsonReference.indexPointer(pointer, index),
                    references = references,
                ),
            )
            index++
        }
        ArrayNode.from(elements)
    }
}

internal fun DocumentMapperCore.serializeReflectArray(
    array: Any,
    seen: IdentityHashMap<Any, Boolean>,
    depth: Int,
    declaredType: Type?,
    path: String,
    pointer: String,
    references: IdentityReferenceTracker?,
): Node {
    references?.register(array, pointer)
    val size = ReflectArray.getLength(array)
    val componentType = elementType(declaredType) ?: array.javaClass.componentType
    val elements = ArrayList<Node>(size)
    return withCycleCheck(array, seen) {
        for (index in 0 until size) {
            elements.add(
                serializeValue(
                    ReflectArray.get(array, index),
                    seen,
                    depth + 1,
                    null,
                    "$path[$index]",
                    componentType,
                    pointer = JsonReference.indexPointer(pointer, index),
                    references = references,
                ),
            )
        }
        ArrayNode.from(elements)
    }
}

/**
 * 判断 Bean 属性是否写出。
 *
 * 字段级 [DocumentInclude] > 类级 [DocumentInclude] > 全局 `writeNulls`。
 * [DocumentIncludePolicy.USE_DEFAULTS] 表示回退到下一优先级。
 */
/** 预判属性能否走标量专用写出路径。 */
internal fun DocumentMapperCore.beanWriteKind(
    accessor: BeanPropertyAccessor,
    serializer: DocumentBaseSerializer<*>?,
): BeanWriteKind {
    if (serializer != null || mapperConfiguration.hasSubtypes) {
        return BeanWriteKind.GENERIC
    }
    val rawType = rawClassOrNull(accessor.valueType) ?: return BeanWriteKind.GENERIC
    if (hasSerializers && findSerializer(rawType) != null) {
        return BeanWriteKind.GENERIC
    }
    return when (rawType) {
        String::class.java, CharSequence::class.java -> BeanWriteKind.STRING
        Boolean::class.javaObjectType, Boolean::class.javaPrimitiveType -> BeanWriteKind.BOOLEAN
        Int::class.javaObjectType, Int::class.javaPrimitiveType -> BeanWriteKind.INT
        Long::class.javaObjectType, Long::class.javaPrimitiveType -> BeanWriteKind.LONG
        Double::class.javaObjectType, Double::class.javaPrimitiveType -> BeanWriteKind.DOUBLE
        else -> BeanWriteKind.GENERIC
    }
}

internal fun DocumentMapperCore.shouldWriteProperty(value: Any?, metadata: DocumentProperty, beanClass: Class<*>): Boolean = when (resolveIncludePolicy(metadata, beanClass)) {
    DocumentIncludePolicy.ALWAYS -> true
    DocumentIncludePolicy.NON_NULL -> value != null
    DocumentIncludePolicy.NON_EMPTY -> !isEmptyPropertyValue(value)
    null, DocumentIncludePolicy.USE_DEFAULTS -> mapperConfiguration.writeNulls || value != null
}

/** 解析字段级/类级 [DocumentInclude]；都没有显式策略时返回 `null`，由全局配置决定。 */
internal fun DocumentMapperCore.resolveIncludePolicy(metadata: DocumentProperty, beanClass: Class<*>): DocumentIncludePolicy? {
    val fieldPolicy = metadata.getAnnotation(DocumentInclude::class.java)?.value
    if (fieldPolicy != null && fieldPolicy != DocumentIncludePolicy.USE_DEFAULTS) {
        return fieldPolicy
    }
    val classPolicy = classIncludePolicy(beanClass)
    if (classPolicy != null && classPolicy != DocumentIncludePolicy.USE_DEFAULTS) {
        return classPolicy
    }
    return null
}

/** 查找类级 [DocumentInclude]（含父类链）。 */
internal fun DocumentMapperCore.classIncludePolicy(type: Class<*>): DocumentIncludePolicy? {
    val cached = classIncludePolicyCache[type]
    if (cached != null) {
        return if (cached === noConverter) null else cached as DocumentIncludePolicy
    }
    var current: Class<*>? = type
    while (current != null && current != Any::class.java) {
        val annotation = current.getAnnotation(DocumentInclude::class.java)
        if (annotation != null) {
            classIncludePolicyCache[type] = annotation.value
            return annotation.value
        }
        current = current.superclass
    }
    classIncludePolicyCache[type] = noConverter
    return null
}

/** [DocumentIncludePolicy.NON_EMPTY] 判空：null、空字符串、空集合/Map/数组都算空值。 */
internal fun DocumentMapperCore.isEmptyPropertyValue(value: Any?): Boolean = when (value) {
    null -> true
    is CharSequence -> value.isEmpty()
    is Collection<*> -> value.isEmpty()
    is Map<*, *> -> value.isEmpty()
    is ByteArray -> value.isEmpty()
    is Array<*> -> value.isEmpty()
    else -> value.javaClass.isArray && ReflectArray.getLength(value) == 0
}

internal fun DocumentMapperCore.serializeBean(
    bean: Any,
    seen: IdentityHashMap<Any, Boolean>,
    depth: Int,
    path: String,
    pointer: String,
    references: IdentityReferenceTracker?,
): Node {
    references?.register(bean, pointer)
    return withCycleCheck(bean, seen) {
        val fields = LinkedHashMap<String, Node>()
        val metadata = beanMetadata(bean.javaClass)
        val creator = metadata.creator
        for (accessor in metadata.readableProperties) {
            val metadata = accessor.metadata
            val value = accessor.read(bean)
            if (!shouldWriteProperty(value, metadata, bean.javaClass)) {
                continue
            }
            val documentName = serializedDocumentName(creator, metadata)
            fields[documentName] = serializeValue(
                value,
                seen,
                depth + 1,
                metadata,
                "$path.${metadata.name}",
                metadata.type,
                pointer = JsonReference.fieldPointer(pointer, documentName),
                references = references,
            )
        }
        ObjectNode.from(fields)
    }
}
