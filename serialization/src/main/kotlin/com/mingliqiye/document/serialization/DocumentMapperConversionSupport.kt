package com.mingliqiye.document.serialization

import com.mingliqiye.document.annotation.DocumentConverter
import com.mingliqiye.document.annotation.DocumentDateTimeFormat
import com.mingliqiye.document.annotation.DocumentDeserializer
import com.mingliqiye.document.annotation.DocumentNumberFormat
import com.mingliqiye.document.annotation.DocumentSerializer
import com.mingliqiye.document.contract.DocumentEnum
import com.mingliqiye.document.core.BinaryNode
import com.mingliqiye.document.core.Node
import com.mingliqiye.document.core.StringNode
import com.mingliqiye.document.serialization.exception.DocumentSerializationException
import java.lang.reflect.GenericArrayType
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type
import java.lang.reflect.TypeVariable
import java.lang.reflect.WildcardType
import java.util.Base64
import java.util.IdentityHashMap
import java.util.LinkedHashMap
import java.util.LinkedHashSet
import java.util.LinkedList
import java.lang.reflect.Array as ReflectArray

/**
 * [DocumentMapperCore] 的转换与类型工具层：字段级/全局 Converter 解析与缓存、
 * 自定义 Serializer/Deserializer、类型擦除工具、集合/Map 创建、枚举与
 * `DocumentEnum` 转换、反射实例化与循环检测。
 *
 * 本文件只承载 `internal` 顶层扩展，不对外暴露额外 API。
 */

internal fun DocumentMapperCore.serializeWithSerializer(
    serializer: DocumentBaseSerializer<*>,
    value: Any,
    property: DocumentProperty?,
    path: String,
): Node {
    @Suppress("UNCHECKED_CAST")
    return (serializer as DocumentBaseSerializer<Any>).serialize(
        value,
        DefaultSerializationContext(this, property, path),
    )
}

internal fun DocumentMapperCore.deserializeWithDeserializer(
    deserializer: DocumentBaseDeserializer<*>,
    node: Node,
    property: DocumentProperty?,
    path: String,
): Any? {
    @Suppress("UNCHECKED_CAST")
    return (deserializer as DocumentBaseDeserializer<Any>).deserialize(
        node,
        DefaultDeserializationContext(this, property, path),
    )
}

internal fun DocumentMapperCore.findSerializer(type: Class<*>): DocumentBaseSerializer<*>? {
    val boxed = boxedType(type)
    return serializers[type]
        ?: serializers[boxed]
        ?: serializers.entries.firstOrNull { it.key.isAssignableFrom(boxed) }?.value
}

internal fun DocumentMapperCore.findDeserializer(type: Class<*>): DocumentBaseDeserializer<*>? {
    val boxed = boxedType(type)
    return deserializers[type]
        ?: deserializers[boxed]
        ?: deserializers.entries.firstOrNull { it.key.isAssignableFrom(boxed) }?.value
}

internal fun DocumentMapperCore.boxedType(type: Class<*>): Class<*> = when (type) {
    java.lang.Boolean.TYPE -> java.lang.Boolean::class.java
    java.lang.Byte.TYPE -> java.lang.Byte::class.java
    java.lang.Short.TYPE -> java.lang.Short::class.java
    java.lang.Integer.TYPE -> java.lang.Integer::class.java
    java.lang.Long.TYPE -> java.lang.Long::class.java
    java.lang.Float.TYPE -> java.lang.Float::class.java
    java.lang.Double.TYPE -> java.lang.Double::class.java
    java.lang.Character.TYPE -> java.lang.Character::class.java
    else -> type
}

/**
 * 解析字段级 [DocumentConverter] 注解。
 *
 * 字段级转换器优先于 Builder 注册的全局转换器。
 */
internal fun DocumentMapperCore.propertyConverter(property: DocumentProperty?): Any? {
    if (property == null) {
        return null
    }
    mapperConfiguration.fieldConverter(property)?.let { return it }
    val cached = propertyConverterCache[property]
    if (cached != null) {
        return if (cached === noConverter) null else cached
    }
    val annotation = property.getAnnotation(DocumentConverter::class.java)
    if (annotation == null) {
        val dateTimeFormat = property.getAnnotation(DocumentDateTimeFormat::class.java)
        if (dateTimeFormat == null) {
            val numberFormat = property.getAnnotation(DocumentNumberFormat::class.java)
            if (numberFormat == null) {
                propertyConverterCache[property] = noConverter
                return null
            }
            val converter = try {
                DocumentNumberFormatConverter(numberFormat.value, numberFormat.locale)
            } catch (e: Exception) {
                throw DocumentSerializationException(
                    "Invalid NumberFormat '${numberFormat.value}' for " +
                        "${property.declaringClass.name}.${property.name}",
                    e,
                )
            }
            propertyConverterCache[property] = converter
            return converter
        }
        val converter = try {
            DocumentDateTimeFormatConverter(dateTimeFormat.value, dateTimeFormat.timezone)
        } catch (e: Exception) {
            throw DocumentSerializationException(
                "Invalid DateTimeFormat '${dateTimeFormat.value}' for " +
                    "${property.declaringClass.name}.${property.name}",
                e,
            )
        }
        propertyConverterCache[property] = converter
        return converter
    }
    val converterType = annotation.value.java
    val converter = converterCache.computeIfAbsent(converterType) {
        instantiateConverter(property, converterType)
    }
    propertyConverterCache[property] = converter
    return converter
}

internal fun DocumentMapperCore.propertySerializer(property: DocumentProperty?): DocumentBaseSerializer<*>? {
    if (property == null) {
        return null
    }
    val cached = propertySerializerCache[property]
    if (cached != null) {
        return if (cached === noConverter) null else cached as DocumentBaseSerializer<*>
    }
    val annotation = property.getAnnotation(DocumentSerializer::class.java)
    if (annotation != null) {
        val instance = annotationConverter(property, annotation.value.java)
        val serializer = instance as? DocumentBaseSerializer<*>
            ?: throw DocumentSerializationException(
                "Serializer ${annotation.value.java.name} for " +
                    "${property.declaringClass.name}.${property.name} " +
                    "must implement DocumentBaseSerializer",
            )
        propertySerializerCache[property] = serializer
        return serializer
    }
    val converter = propertyConverter(property)
    val serializer = converter as? DocumentBaseSerializer<*>
    propertySerializerCache[property] = serializer ?: noConverter
    return serializer
}

internal fun DocumentMapperCore.propertyDeserializer(property: DocumentProperty?): DocumentBaseDeserializer<*>? {
    if (property == null) {
        return null
    }
    val cached = propertyDeserializerCache[property]
    if (cached != null) {
        return if (cached === noConverter) null else cached as DocumentBaseDeserializer<*>
    }
    val annotation = property.getAnnotation(DocumentDeserializer::class.java)
    if (annotation != null) {
        val instance = annotationConverter(property, annotation.value.java)
        val deserializer = instance as? DocumentBaseDeserializer<*>
            ?: throw DocumentSerializationException(
                "Deserializer ${annotation.value.java.name} for " +
                    "${property.declaringClass.name}.${property.name} " +
                    "must implement DocumentBaseDeserializer",
            )
        propertyDeserializerCache[property] = deserializer
        return deserializer
    }
    val converter = propertyConverter(property)
    val deserializer = converter as? DocumentBaseDeserializer<*>
    propertyDeserializerCache[property] = deserializer ?: noConverter
    return deserializer
}

internal fun DocumentMapperCore.annotationConverter(property: DocumentProperty, converterType: Class<*>): Any = converterCache.computeIfAbsent(converterType) {
    instantiateConverter(property, converterType)
}

internal fun DocumentMapperCore.instantiateConverter(property: DocumentProperty, converterType: Class<*>): Any {
    val instance = objectInstance(converterType) ?: constructorInstance(property, converterType)
    if (instance !is DocumentBaseSerializer<*> && instance !is DocumentBaseDeserializer<*>) {
        throw DocumentSerializationException(
            "Converter ${converterType.name} for " +
                "${property.declaringClass.name}.${property.name} must implement DocumentBaseSerializer or DocumentBaseDeserializer",
        )
    }
    return instance
}

internal fun DocumentMapperCore.objectInstance(type: Class<*>): Any? {
    val field = try {
        type.getDeclaredField("INSTANCE")
    } catch (_: NoSuchFieldException) {
        return null
    }
    if (!Modifier.isStatic(field.modifiers)) {
        return null
    }
    return try {
        field.isAccessible = true
        val instance = field.get(null)
        instance.takeIf { type.isInstance(it) }
    } catch (e: ReflectiveOperationException) {
        throw DocumentSerializationException("Cannot access converter instance ${type.name}", e)
    }
}

internal fun DocumentMapperCore.constructorInstance(property: DocumentProperty, type: Class<*>): Any {
    val constructor = try {
        type.getDeclaredConstructor()
    } catch (e: NoSuchMethodException) {
        throw DocumentSerializationException(
            "Converter ${type.name} for ${property.declaringClass.name}.${property.name} " +
                "must have a no-arg constructor",
            e,
        )
    }
    return try {
        constructor.isAccessible = true
        constructor.newInstance()
    } catch (e: ReflectiveOperationException) {
        throw DocumentSerializationException(
            "Cannot instantiate converter ${type.name} for " +
                "${property.declaringClass.name}.${property.name}",
            e,
        )
    }
}

internal fun DocumentMapperCore.binaryValue(node: Node, path: String): ByteArray = when (node) {
    is BinaryNode -> node.value
    is StringNode -> Base64.getDecoder().decode(node.value)
    else -> throw DocumentSerializationException("Expected binary or Base64 string at $path")
}

/**
 * 处理文档 `null` 赋给 Java 基本类型的场景。
 *
 * [DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES] 开启时抛出
 * [DocumentSerializationException]（信息包含字段路径与目标基本类型）；
 * 关闭（默认）时返回该基本类型的 Java 默认值，保持既有行为。
 */
internal fun DocumentMapperCore.nullPrimitiveValue(type: Class<*>, path: String): Any {
    if (mapperConfiguration.isEnabled(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)) {
        throw DocumentSerializationException(
            "Cannot assign null to primitive type ${type.name} at $path " +
                "(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES is enabled)",
        )
    }
    return primitiveDefault(type)
}

internal fun DocumentMapperCore.primitiveDefault(type: Class<*>): Any = when (type) {
    java.lang.Boolean.TYPE -> false
    java.lang.Character.TYPE -> '\u0000'
    java.lang.Byte.TYPE -> 0.toByte()
    java.lang.Short.TYPE -> 0.toShort()
    java.lang.Integer.TYPE -> 0
    java.lang.Long.TYPE -> 0L
    java.lang.Float.TYPE -> 0.0f
    java.lang.Double.TYPE -> 0.0
    else -> throw DocumentSerializationException("Unsupported primitive constructor parameter type ${type.name}")
}

internal fun DocumentMapperCore.rawClassOrNull(type: Type?): Class<*>? = when (type) {
    null -> null
    is Class<*> -> type
    is ParameterizedType -> type.rawType as? Class<*>
    is GenericArrayType -> rawClassOrNull(type.genericComponentType)
        ?.let { ReflectArray.newInstance(it, 0).javaClass }

    is WildcardType -> rawClassOrNull(type.upperBounds.firstOrNull())
    is TypeVariable<*> -> rawClassOrNull(type.bounds.firstOrNull())
    else -> null
}

internal fun DocumentMapperCore.readDocumentEnum(type: Class<*>, node: Node, path: String): Any? {
    val valueType = documentEnumValueType(type) ?: return enumValue(type, node.asString(), path)
    val value = deserializeValue(node, valueType, path, polymorphic = false)
    return documentEnumValue(type, value, path)
}

internal fun DocumentMapperCore.readDocumentEnum(type: Class<*>, reader: DocumentValueReader, path: String): Any? {
    val valueType = documentEnumValueType(type) ?: return enumValue(type, reader.readString(), path)
    val value = deserializeValue(reader.readNode(), valueType, path, polymorphic = false)
    return documentEnumValue(type, value, path)
}

internal fun DocumentMapperCore.documentEnumValue(type: Class<*>, value: Any?, path: String): Any {
    val constants = type.enumConstants ?: throw DocumentSerializationException("Not an enum at $path")
    return constants.firstOrNull { constant ->
        constant is DocumentEnum<*> && constant.getEnumValue() == value
    } ?: throw DocumentSerializationException("Unknown enum value '$value' at $path")
}

internal fun DocumentMapperCore.documentEnumValueFromText(type: Class<*>, text: String, path: String): Any {
    if (documentEnumValueType(type) == null) {
        return enumValue(type, text, path)
    }
    val constants = type.enumConstants ?: throw DocumentSerializationException("Not an enum at $path")
    return constants.firstOrNull { constant ->
        constant is DocumentEnum<*> && constant.getEnumValue()?.toString() == text
    } ?: throw DocumentSerializationException("Unknown enum value '$text' at $path")
}

internal fun DocumentMapperCore.documentEnumValueType(type: Class<*>): Class<*>? {
    val visited = HashSet<Class<*>>()

    fun resolve(current: Class<*>): Class<*>? {
        if (!visited.add(current)) {
            return null
        }
        for (genericInterface in current.genericInterfaces) {
            val raw = when (genericInterface) {
                is Class<*> -> genericInterface
                is ParameterizedType -> genericInterface.rawType as? Class<*>
                else -> null
            } ?: continue
            if (raw == DocumentEnum::class.java) {
                val argument = (genericInterface as? ParameterizedType)?.actualTypeArguments?.firstOrNull()
                return when (argument) {
                    is Class<*> -> argument
                    is ParameterizedType -> argument.rawType as? Class<*>
                    else -> null
                }
            }
            resolve(raw)?.let { return it }
        }
        return current.superclass?.let { resolve(it) }
    }

    return resolve(type)
}

internal fun DocumentMapperCore.enumValue(type: Class<*>, name: String, path: String): Any {
    val constants = type.enumConstants ?: throw DocumentSerializationException("Not an enum at $path")
    return constants.firstOrNull { (it as Enum<*>).name == name }
        ?: throw DocumentSerializationException("Unknown enum value '$name' at $path")
}

@Suppress("UNCHECKED_CAST")
internal fun DocumentMapperCore.newCollection(type: Class<*>): MutableCollection<Any?> {
    if (!type.isInterface && !Modifier.isAbstract(type.modifiers)) {
        try {
            return newInstance(type) as MutableCollection<Any?>
        } catch (_: Exception) {
            // 回退到标准集合。
        }
    }
    return when {
        Set::class.java.isAssignableFrom(type) -> LinkedHashSet()
        java.util.Queue::class.java.isAssignableFrom(type) -> LinkedList()
        else -> ArrayList()
    }
}

@Suppress("UNCHECKED_CAST")
internal fun DocumentMapperCore.newMap(type: Class<*>): MutableMap<Any?, Any?> {
    if (!type.isInterface && !Modifier.isAbstract(type.modifiers)) {
        try {
            return newInstance(type) as MutableMap<Any?, Any?>
        } catch (_: Exception) {
            // 回退到 LinkedHashMap。
        }
    }
    return LinkedHashMap()
}

internal fun DocumentMapperCore.instantiate(type: Class<*>): Any {
    val constructor = try {
        constructorCache.computeIfAbsent(type) {
            type.getDeclaredConstructor().apply { isAccessible = true }
        }
    } catch (e: NoSuchMethodException) {
        throw DocumentSerializationException(
            "Cannot instantiate ${type.name}: no @DocumentCreator constructor, " +
                "no @DocumentBuilder static factory method and no no-arg constructor",
            e,
        )
    } catch (e: Exception) {
        throw DocumentSerializationException("Cannot instantiate ${type.name}", e)
    }
    return try {
        constructor.newInstance()
    } catch (e: Exception) {
        throw DocumentSerializationException("Cannot instantiate ${type.name}", e)
    }
}

internal fun DocumentMapperCore.newInstance(type: Class<*>): Any {
    val constructor = constructorCache.computeIfAbsent(type) {
        type.getDeclaredConstructor().apply { isAccessible = true }
    }
    return constructor.newInstance()
}

internal fun DocumentMapperCore.invoke(method: Method, target: Any, vararg args: Any?): Any? = try {
    method.isAccessible = true
    method.invoke(target, *args)
} catch (e: Exception) {
    throw DocumentSerializationException("Cannot invoke ${method.name}", e)
}

internal fun DocumentMapperCore.rawClass(type: Type): Class<*> = when (type) {
    is Class<*> -> type
    is ParameterizedType -> type.rawType as? Class<*>
        ?: throw DocumentSerializationException("Unsupported component type: $type")

    is GenericArrayType -> ReflectArray.newInstance(rawClass(type.genericComponentType), 0).javaClass
    is WildcardType -> rawClass(type.upperBounds.firstOrNull() ?: Any::class.java)
    is TypeVariable<*> -> rawClass(type.bounds.firstOrNull() ?: Any::class.java)
    else -> throw DocumentSerializationException("Unsupported component type: $type")
}

internal inline fun <T> DocumentMapperCore.withCycleCheck(
    value: Any,
    seen: IdentityHashMap<Any, Boolean>,
    block: () -> T,
): T {
    if (seen.put(value, true) != null) {
        throw DocumentSerializationException("Circular reference detected: ${value.javaClass.name}")
    }
    return try {
        block()
    } finally {
        seen.remove(value)
    }
}
