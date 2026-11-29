package com.mingliqiye.document.serialization

import com.mingliqiye.document.core.Node
import com.mingliqiye.document.core.NullNode
import com.mingliqiye.document.core.ObjectNode
import com.mingliqiye.document.serialization.exception.DocumentSerializationException
import java.lang.reflect.Modifier
import java.lang.reflect.Type
import java.util.IdentityHashMap
import java.util.LinkedHashMap

/**
 * [DocumentMapper] 的合并引擎：[DocumentMapper.merge] 的实现细节（浅合并/深合并、
 * 不可变 Bean 重建、未知字段校验）。
 *
 * 只含 `internal` 顶层扩展，通过隐式 receiver 访问 [DocumentMapperCore] 的状态；
 * 不对外暴露额外 API。
 */

/**
 * 合并对象节点到已有实例。
 *
 * 可变 Bean 就地写入；不可变 Bean 重建实例。嵌套字段是否递归由
 * [MergePolicy.deepMerge] 决定。
 */
internal fun DocumentMapperCore.mergeValue(
    node: Node,
    instance: Any,
    type: Class<*>,
    path: DecodePath,
    policy: MergePolicy,
): Any {
    if (!node.isObject) {
        throw DocumentSerializationException(
            "Merge requires an object node at $path but was ${node.type}",
        )
    }
    val objectNode = node.asObject()
    val creator = beanCreator(type)
    if (creator != null || beanBuilderFor(type) != null) {
        return mergeImmutableBean(objectNode, instance, type, creator, path, policy)
    }
    if (!isMutableMergeType(type)) {
        throw DocumentSerializationException(
            "Type ${type.name} at $path does not support merge; merge target must be a Bean",
        )
    }
    failOnUnknownMergeFields(objectNode, type, creator = null, path = path)
    val metadata = beanMetadata(type)
    for ((fieldName, patchNode) in objectNode.asMap()) {
        val accessor = metadata.property(fieldName) ?: continue
        if (!accessor.canWrite) {
            // 只读属性：文档中即使出现也直接跳过，不报错。
            continue
        }
        if (policy.skipNulls && patchNode is NullNode) {
            continue
        }
        val current = if (accessor.canRead) accessor.read(instance) else null
        val mark = path.mark()
        path.field(fieldName)
        val merged = mergePropertyValue(patchNode, current, accessor, policy, path)
        path.truncate(mark)
        accessor.write(instance, merged)
    }
    return instance
}

/** 合并单个属性值：可深合并的嵌套 Bean 递归合并，其余按完整反序列化覆盖。 */
internal fun DocumentMapperCore.mergePropertyValue(
    patchNode: Node,
    current: Any?,
    accessor: BeanPropertyAccessor,
    policy: MergePolicy,
    path: DecodePath,
): Any? {
    if (!policy.deepMerge || current == null || patchNode !is ObjectNode) {
        return deserializeForMerge(patchNode, accessor.valueType, accessor.metadata, path)
    }
    val declaredType = rawClassOrNull(accessor.valueType)
        ?: return deserializeForMerge(patchNode, accessor.valueType, accessor.metadata, path)
    if (mapperConfiguration.hasSubtypes && mapperConfiguration.subtypeRegistry(declaredType) != null) {
        // 多态声明字段需要先按类型属性解析子类，直接整体替换。
        return deserializeForMerge(patchNode, accessor.valueType, accessor.metadata, path)
    }
    val actualType = current.javaClass
    if (!declaredType.isAssignableFrom(actualType) || !isRegularBeanType(declaredType)) {
        return deserializeForMerge(patchNode, accessor.valueType, accessor.metadata, path)
    }
    return mergeValue(patchNode, current, actualType, path, policy)
}

/**
 * 合并不可变 Bean：把已有对象的序列化结果与文档字段叠加后重新反序列化。
 *
 * 构造函数注入类型的字段没有 setter，无法就地写入；通过“已有值 + 覆盖字段”
 * 重新调用 canonical / `@DocumentCreator` 构造器得到新实例。
 */
internal fun DocumentMapperCore.mergeImmutableBean(
    objectNode: ObjectNode,
    instance: Any,
    type: Class<*>,
    creator: BeanCreatorMetadata?,
    path: DecodePath,
    policy: MergePolicy,
): Any {
    failOnUnknownMergeFields(objectNode, type, creator, path)
    val existing = serializeValue(instance, IdentityHashMap(), 0, null, path.toString())
    if (existing !is ObjectNode) {
        throw DocumentSerializationException(
            "Cannot merge immutable type ${type.name} at $path: serialized value is not an object",
        )
    }
    val mergedFields = LinkedHashMap<String, Node>(existing.asMap())
    for ((fieldName, patchNode) in objectNode.asMap()) {
        if (policy.skipNulls && patchNode is NullNode) {
            continue
        }
        val current = mergedFields[fieldName]
        mergedFields[fieldName] = overlayMergeNode(current, patchNode, policy)
    }
    return deserializeValue(ObjectNode.from(mergedFields), type, path.toString())
        ?: throw DocumentSerializationException("Cannot merge immutable type ${type.name} at $path")
}

/** 叠加单个字段节点；深合并时递归合并对象节点。 */
internal fun DocumentMapperCore.overlayMergeNode(current: Node?, patchNode: Node, policy: MergePolicy): Node = if (policy.deepMerge && current is ObjectNode && patchNode is ObjectNode) {
    val fields = LinkedHashMap<String, Node>(current.asMap())
    for ((fieldName, nestedPatch) in patchNode.asMap()) {
        if (policy.skipNulls && nestedPatch is NullNode) {
            continue
        }
        fields[fieldName] = overlayMergeNode(fields[fieldName], nestedPatch, policy)
    }
    ObjectNode.from(fields)
} else {
    patchNode
}

/** 合并路径的未知字段校验：只允许 Bean 已知字段（含只读/忽略属性）与构造参数名。 */
internal fun DocumentMapperCore.failOnUnknownMergeFields(
    objectNode: ObjectNode,
    type: Class<*>,
    creator: BeanCreatorMetadata?,
    path: DecodePath,
) {
    if (!mapperConfiguration.failOnUnknownFields) {
        return
    }
    val knownFields = beanMetadata(type).knownFields
    val creatorNames = creator?.documentNames.orEmpty()
    for (key in objectNode.keys) {
        if (key !in knownFields && key !in creatorNames) {
            throw DocumentSerializationException("Unknown field '$key' for ${type.name} at $path")
        }
    }
}

/** 目标是否为可就地写入的普通可变 Bean。 */
internal fun DocumentMapperCore.isMutableMergeType(type: Class<*>): Boolean = isRegularBeanType(type) &&
    !type.isInterface &&
    !Modifier.isAbstract(type.modifiers) &&
    beanCreator(type) == null &&
    beanBuilderFor(type) == null

/** 排除标量、容器、数组、Node 等不能按 Bean 深合并的类型。 */
internal fun DocumentMapperCore.isRegularBeanType(type: Class<*>): Boolean = when {
    type.isPrimitive || type.isArray -> false
    type == String::class.java || type == CharSequence::class.java || type == Char::class.java -> false
    type == Boolean::class.java || type == java.lang.Boolean::class.java -> false
    Number::class.java.isAssignableFrom(type) -> false
    type.isEnum -> false
    Collection::class.java.isAssignableFrom(type) -> false
    Map::class.java.isAssignableFrom(type) -> false
    Node::class.java.isAssignableFrom(type) -> false
    type == Any::class.java -> false
    else -> true
}

internal fun DocumentMapperCore.deserializeForMerge(
    node: Node,
    type: Type,
    property: DocumentProperty?,
    path: DecodePath,
): Any? = deserializeValue(node, type, path.toString(), property)
