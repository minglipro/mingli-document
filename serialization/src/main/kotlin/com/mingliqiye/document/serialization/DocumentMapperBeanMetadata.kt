package com.mingliqiye.document.serialization

import com.mingliqiye.document.annotation.DocumentBuild
import com.mingliqiye.document.annotation.DocumentBuilder
import com.mingliqiye.document.annotation.DocumentCreator
import com.mingliqiye.document.annotation.DocumentName
import com.mingliqiye.document.annotation.DocumentNaming
import com.mingliqiye.document.serialization.exception.DocumentSerializationException
import java.beans.IntrospectionException
import java.beans.Introspector
import java.beans.PropertyDescriptor
import java.lang.reflect.AnnotatedElement
import java.lang.reflect.Constructor
import java.lang.reflect.Field
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.lang.reflect.Parameter
import java.lang.reflect.Type
import java.util.LinkedHashMap
import java.util.LinkedHashSet
import java.util.concurrent.ConcurrentHashMap

/**
 * [DocumentMapperCore] 的 Bean 元数据层：属性元数据缓存、Bean 元数据、
 * `@DocumentCreator` / record canonical 构造器与 `@DocumentBuilder` 工厂解析。
 *
 * 本文件只承载 `internal` 顶层扩展；通过隐式 receiver 访问 [DocumentMapperCore] 的
 * 缓存与配置，不对外暴露额外 API。
 */

internal fun DocumentMapperCore.beanProperties(type: Class<*>): List<PropertyDescriptor> = propertyCache.computeIfAbsent(type) {
    try {
        Introspector.getBeanInfo(type, Any::class.java).propertyDescriptors.toList()
    } catch (e: IntrospectionException) {
        throw DocumentSerializationException("Cannot introspect ${type.name}", e)
    }
}

internal fun DocumentMapperCore.documentProperty(type: Class<*>, property: PropertyDescriptor): DocumentProperty = documentPropertyCache.computeIfAbsent(type) { ConcurrentHashMap() }
    .computeIfAbsent(property.name) { createDocumentProperty(type, property) }

internal fun DocumentMapperCore.documentProperty(type: Class<*>, field: Field): DocumentProperty = documentPropertyCache.computeIfAbsent(type) { ConcurrentHashMap() }
    .computeIfAbsent(field.name) { createDocumentProperty(type, field) }

internal fun DocumentMapperCore.documentProperty(
    type: Class<*>,
    name: String,
    elements: List<AnnotatedElement>,
    propertyType: Type,
): DocumentProperty = documentPropertyCache.computeIfAbsent(type) { ConcurrentHashMap() }
    .computeIfAbsent(name) { createDocumentProperty(type, name, elements, propertyType) }

internal fun DocumentMapperCore.createDocumentProperty(type: Class<*>, property: PropertyDescriptor): DocumentProperty {
    val field = findField(type, property.name)
    val elements = listOfNotNull(property.readMethod, property.writeMethod, field)
    val propertyType = property.readMethod?.genericReturnType
        ?: property.writeMethod?.genericParameterTypes?.firstOrNull()
        ?: property.propertyType
    return createDocumentProperty(type, property.name, elements, propertyType)
}

/**
 * 构造由任意注解元素（方法/字段）描述的属性元数据。
 *
 * 用于 JavaBeans Introspector 不识别、但符合 Builder 流式 setter 约定的属性：
 * `setXxx(value)` 返回 Builder 自身而不是 `void`。
 */
internal fun DocumentMapperCore.createDocumentProperty(
    type: Class<*>,
    name: String,
    elements: List<AnnotatedElement>,
    propertyType: Type,
): DocumentProperty = DefaultDocumentProperty(
    type,
    name,
    propertyType,
    elements,
    propertyMetadataResolver?.resolve(type, name).orEmpty(),
    mapperConfiguration.namingStrategy,
)

internal fun DocumentMapperCore.createDocumentProperty(type: Class<*>, field: Field): DocumentProperty = DefaultDocumentProperty(
    type,
    field.name,
    field.genericType,
    listOf(field),
    propertyMetadataResolver?.resolve(type, field.name).orEmpty(),
    mapperConfiguration.namingStrategy,
)

/**
 * 获取类型反序列化时要使用的构造器元数据；没有标注时返回 `null`。
 *
 * 优先使用 [DocumentCreator] 标注的构造器；没有标注的 Java record 回退到
 * canonical constructor（运行在 JDK 8 时 record 不存在，不影响普通 Bean）。
 * 结果按类型缓存，同一类型只解析一次反射信息。
 */
internal fun DocumentMapperCore.beanCreator(type: Class<*>): BeanCreatorMetadata? {
    val cached = beanCreatorCache.computeIfAbsent(type) {
        createBeanCreator(type) ?: createRecordBeanCreator(type) ?: noBeanCreator
    }
    return if (cached === noBeanCreator) null else cached as BeanCreatorMetadata
}

internal fun DocumentMapperCore.createBeanCreator(type: Class<*>): BeanCreatorMetadata? {
    var selected: Constructor<*>? = null
    for (constructor in type.declaredConstructors) {
        if (!constructor.isAnnotationPresent(DocumentCreator::class.java)) {
            continue
        }
        if (selected != null) {
            throw DocumentSerializationException("Multiple @DocumentCreator constructors on ${type.name}")
        }
        selected = constructor
    }
    val constructor = selected ?: return null
    try {
        constructor.isAccessible = true
    } catch (e: Exception) {
        throw DocumentSerializationException("Cannot access @DocumentCreator constructor of ${type.name}", e)
    }
    val parameters = constructor.parameters.mapIndexed { index, parameter ->
        createBeanCreatorParameter(type, index, parameter)
    }
    val duplicates = parameters.groupBy { it.documentName }.filterValues { it.size > 1 }.keys
    if (duplicates.isNotEmpty()) {
        throw DocumentSerializationException(
            "Duplicate @DocumentCreator parameter document names $duplicates on ${type.name}",
        )
    }
    return BeanCreatorMetadata(type, constructor, parameters)
}

internal fun DocumentMapperCore.createBeanCreatorParameter(type: Class<*>, index: Int, parameter: Parameter): BeanCreatorParameter {
    val annotation = parameter.getAnnotation(DocumentName::class.java)
    val namingAnnotation = parameter.getAnnotation(DocumentNaming::class.java)
    val javaName = parameter.name.takeIf { parameter.isNamePresent }
    val parameterNaming = namingAnnotation?.value?.toPropertyNamingStrategy()
    val explicitDocumentName = annotation?.value
        ?: parameterNaming?.let { strategy ->
            javaName?.let { strategy.translate(it) }
                ?: throw DocumentSerializationException(
                    "Constructor parameter $index of ${type.name} has no @DocumentName annotation and its name " +
                        "is not available at runtime; annotate the parameter with @DocumentName or compile with -parameters",
                )
        }
    val documentName = explicitDocumentName
        ?: javaName?.let { creatorParameterProperty(type, it)?.documentName }
        ?: javaName?.let { (classNamingStrategy(type) ?: mapperConfiguration.namingStrategy).translate(it) }
        ?: throw DocumentSerializationException(
            "Constructor parameter $index of ${type.name} has no @DocumentName annotation and its name " +
                "is not available at runtime; annotate the parameter with @DocumentName or compile with -parameters",
        )
    return BeanCreatorParameter(
        index,
        javaName,
        documentName,
        explicitDocumentName,
        parameter.parameterizedType,
    )
}

/**
 * 查找与构造参数同名的 JavaBeans 属性元数据，用于让构造参数继承字段/getter 上的
 * [DocumentName] / [DocumentNaming] 命名结果，保证读写字段名对称。
 */
internal fun DocumentMapperCore.creatorParameterProperty(type: Class<*>, javaName: String): DocumentProperty? = try {
    beanProperties(type).firstOrNull { it.name == javaName }?.let { documentProperty(type, it) }
} catch (_: DocumentSerializationException) {
    null
}

/**
 * 为 Java record 生成隐式 [DocumentCreator] 元数据：绑定 canonical constructor。
 *
 * record 没有无参构造器、组件访问器也不符合 JavaBeans getter 约定，因此没有
 * 显式 [DocumentCreator] 时按 record 组件顺序绑定 canonical constructor；
 * 组件名即规范构造参数名，默认作为文档字段名，可用 [DocumentName] 覆盖。
 * 运行环境没有 `record-support` 实现时 [JavaRecordSupportLoader] 不可用，本方法返回 `null`。
 */
internal fun DocumentMapperCore.createRecordBeanCreator(type: Class<*>): BeanCreatorMetadata? {
    if (!JavaRecordSupportLoader.isRecord(type)) {
        return null
    }
    val components = JavaRecordSupportLoader.components(type)
    val constructor = findCanonicalRecordConstructor(type, components)
        ?: throw DocumentSerializationException(
            "Cannot find canonical constructor of record ${type.name}; " +
                "declare an @DocumentCreator constructor instead",
        )
    try {
        constructor.isAccessible = true
    } catch (e: Exception) {
        throw DocumentSerializationException(
            "Cannot access canonical constructor of record ${type.name}",
            e,
        )
    }
    val parameters = components.mapIndexed { index, component ->
        createRecordBeanCreatorParameter(type, constructor, index, component)
    }
    val duplicates = parameters.filterNot { it.ignored }
        .groupBy { it.documentName }
        .filterValues { it.size > 1 }
        .keys
    if (duplicates.isNotEmpty()) {
        throw DocumentSerializationException(
            "Duplicate record component document names $duplicates on ${type.name}",
        )
    }
    return BeanCreatorMetadata(type, constructor, parameters)
}

internal fun DocumentMapperCore.createRecordBeanCreatorParameter(
    type: Class<*>,
    constructor: Constructor<*>,
    index: Int,
    component: JavaRecordComponentInfo,
): BeanCreatorParameter {
    val elements = listOfNotNull(
        constructor.parameters.getOrNull(index),
        component.accessor,
        findField(type, component.name),
        component.element,
    )
    val property = documentProperty(type, component.name, elements, component.type)
    return BeanCreatorParameter(
        index,
        component.name,
        property.documentName,
        property.getAnnotation(DocumentName::class.java)?.value,
        component.type,
        property.isIgnored(),
    )
}

/**
 * 查找 record 的 canonical constructor。
 *
 * 以组件泛型类型的擦除类型按顺序匹配构造参数类型；record 的 canonical
 * constructor 签名必须与组件列表一致。
 */
internal fun DocumentMapperCore.findCanonicalRecordConstructor(
    type: Class<*>,
    components: List<JavaRecordComponentInfo>,
): Constructor<*>? {
    val expectedTypes = components.map { component ->
        try {
            rawClass(component.type)
        } catch (_: DocumentSerializationException) {
            return null
        }
    }
    return type.declaredConstructors.firstOrNull { constructor ->
        constructor.parameterCount == expectedTypes.size &&
            constructor.parameterTypes.indices.all { constructor.parameterTypes[it] == expectedTypes[it] }
    }
}

/**
 * 获取类型上 [com.mingliqiye.document.annotation.DocumentBuilder] 标注的静态工厂
 * 元数据；没有标注时返回 `null`。
 *
 * 结果按类型缓存，同一类型只解析一次反射信息。
 */
internal fun DocumentMapperCore.beanBuilder(type: Class<*>): BeanBuilderMetadata? {
    val cached = beanBuilderCache.computeIfAbsent(type) { createBeanBuilder(type) ?: noBeanBuilder }
    return if (cached === noBeanBuilder) null else cached as BeanBuilderMetadata
}

/**
 * 判断类型是否适用 Builder 模式反序列化。
 *
 * 只有没有 [DocumentCreator] 构造器且没有无参构造器的类型，才回退到
 * [com.mingliqiye.document.annotation.DocumentBuilder] 静态工厂。
 */
internal fun DocumentMapperCore.beanBuilderFor(type: Class<*>): BeanBuilderMetadata? {
    val cached = beanBuilderForCache[type]
    if (cached != null) {
        return if (cached === noBeanBuilder) null else cached as BeanBuilderMetadata
    }
    val builder = if (beanCreator(type) != null || hasNoArgConstructor(type)) {
        null
    } else {
        beanBuilder(type)
    }
    beanBuilderForCache[type] = builder ?: noBeanBuilder
    return builder
}

internal fun DocumentMapperCore.hasBeanConstruction(type: Class<*>): Boolean = beanConstructionCache.computeIfAbsent(type) {
    beanCreator(type) != null || beanBuilderFor(type) != null
}

internal fun DocumentMapperCore.hasNoArgConstructor(type: Class<*>): Boolean = noArgConstructorCache.computeIfAbsent(type) {
    try {
        type.getDeclaredConstructor()
        true
    } catch (_: NoSuchMethodException) {
        false
    }
}

internal fun DocumentMapperCore.createBeanBuilder(type: Class<*>): BeanBuilderMetadata? {
    var selected: Method? = null
    for (method in type.declaredMethods) {
        if (!method.isAnnotationPresent(DocumentBuilder::class.java)) {
            continue
        }
        if (selected != null) {
            throw DocumentSerializationException(
                "Multiple @DocumentBuilder static factory methods on ${type.name}",
            )
        }
        selected = method
    }
    val factory = selected ?: return null
    if (!Modifier.isStatic(factory.modifiers)) {
        throw DocumentSerializationException(
            "@DocumentBuilder method ${factory.name} on ${type.name} must be static",
        )
    }
    if (factory.parameterCount != 0) {
        throw DocumentSerializationException(
            "@DocumentBuilder method ${factory.name} on ${type.name} must have no parameters",
        )
    }
    val builderType = factory.returnType
    if (builderType.isPrimitive || builderType.isArray || builderType == Void::class.java) {
        throw DocumentSerializationException(
            "@DocumentBuilder method ${factory.name} on ${type.name} must return a builder type",
        )
    }
    try {
        factory.isAccessible = true
    } catch (e: Exception) {
        throw DocumentSerializationException(
            "Cannot access @DocumentBuilder method ${factory.name} on ${type.name}",
            e,
        )
    }
    val buildMethod = findBuildMethod(type, builderType)
    return BeanBuilderMetadata(type, builderType, factory, buildMethod)
}

/**
 * 查找 Builder 上把 Builder 转换为目标对象的方法。
 *
 * 优先使用 [com.mingliqiye.document.annotation.DocumentBuild] 标注的方法；
 * 没有标注时回退到无参 `build()`。
 */
internal fun DocumentMapperCore.findBuildMethod(ownerType: Class<*>, builderType: Class<*>): Method {
    val annotated = builderType.declaredMethods.filter {
        it.isAnnotationPresent(DocumentBuild::class.java)
    }
    if (annotated.size > 1) {
        throw DocumentSerializationException(
            "Multiple @DocumentBuild methods on builder ${builderType.name} for ${ownerType.name}",
        )
    }
    val method = annotated.firstOrNull() ?: defaultBuildMethod(builderType)
        ?: throw DocumentSerializationException(
            "No build method on builder ${builderType.name} for ${ownerType.name}; " +
                "annotate a no-arg method returning ${ownerType.name} with @DocumentBuild " +
                "or add a no-arg build() method",
        )
    if (Modifier.isStatic(method.modifiers)) {
        throw DocumentSerializationException(
            "@DocumentBuild method ${method.name} on builder ${builderType.name} " +
                "for ${ownerType.name} must not be static",
        )
    }
    if (method.parameterCount != 0) {
        throw DocumentSerializationException(
            "@DocumentBuild method ${method.name} on builder ${builderType.name} " +
                "for ${ownerType.name} must have no parameters",
        )
    }
    if (!ownerType.isAssignableFrom(method.returnType)) {
        throw DocumentSerializationException(
            "@DocumentBuild method ${method.name} on builder ${builderType.name} " +
                "for ${ownerType.name} must return ${ownerType.name} but returns " +
                method.returnType.name,
        )
    }
    try {
        method.isAccessible = true
    } catch (e: Exception) {
        throw DocumentSerializationException(
            "Cannot access @DocumentBuild method ${method.name} on builder ${builderType.name}",
            e,
        )
    }
    return method
}

internal fun DocumentMapperCore.defaultBuildMethod(builderType: Class<*>): Method? {
    var current: Class<*>? = builderType
    while (current != null && current != Any::class.java) {
        for (method in current.declaredMethods) {
            if (method.name != "build" ||
                method.isSynthetic ||
                method.isBridge ||
                Modifier.isStatic(method.modifiers) ||
                method.parameterCount != 0
            ) {
                continue
            }
            return method
        }
        current = current.superclass
    }
    return null
}

/**
 * 调用 [com.mingliqiye.document.annotation.DocumentBuilder] 静态工厂方法创建 Builder 实例。
 */
internal fun DocumentMapperCore.newBuilderInstance(builder: BeanBuilderMetadata, path: String): Any {
    val instance = try {
        builder.factory.invoke(null)
    } catch (e: InvocationTargetException) {
        throw DocumentSerializationException(
            "@DocumentBuilder factory method of ${builder.ownerType.name} threw an exception at $path",
            e.targetException,
        )
    } catch (e: ReflectiveOperationException) {
        throw DocumentSerializationException(
            "Cannot invoke @DocumentBuilder factory method of ${builder.ownerType.name} at $path",
            e,
        )
    }
    return instance ?: throw DocumentSerializationException(
        "@DocumentBuilder factory method of ${builder.ownerType.name} returned null at $path",
    )
}

/**
 * 调用 [com.mingliqiye.document.annotation.DocumentBuild] 方法把 Builder 转换为目标对象。
 */
internal fun DocumentMapperCore.buildBean(builder: BeanBuilderMetadata, builderInstance: Any, path: String): Any {
    val result = try {
        builder.buildMethod.invoke(builderInstance)
    } catch (e: InvocationTargetException) {
        throw DocumentSerializationException(
            "@DocumentBuild method of ${builder.ownerType.name} threw an exception at $path",
            e.targetException,
        )
    } catch (e: ReflectiveOperationException) {
        throw DocumentSerializationException(
            "Cannot invoke @DocumentBuild method of ${builder.ownerType.name} at $path",
            e,
        )
    }
    if (!builder.ownerType.isInstance(result)) {
        throw DocumentSerializationException(
            "@DocumentBuild method of ${builder.ownerType.name} returned " +
                "${result?.javaClass?.name ?: "null"} at $path",
        )
    }
    return result
}

/**
 * 计算序列化时使用的文档字段名。
 *
 * 类型存在 [DocumentCreator] 构造器、构造参数可反射出 Java 参数名且与属性同名时，
 * 参数上显式的 [DocumentName] 同时用于写出，保证不可变 Bean 的读写字段名对称；
 * 否则沿用属性自身的文档字段名。
 */
internal fun DocumentMapperCore.serializedDocumentName(creator: BeanCreatorMetadata?, metadata: DocumentProperty): String = creator?.parameterByJavaName(metadata.name)?.explicitDocumentName ?: metadata.documentName

internal fun DocumentMapperCore.beanMetadata(type: Class<*>): BeanMetadata {
    val recentType = recentBeanMetadataType
    if (recentType === type) {
        recentBeanMetadata?.let { return it }
    }
    if (secondBeanMetadataType === type) {
        secondBeanMetadata?.let { return it }
    }
    val metadata = beanMetadataCache.computeIfAbsent(type, ::createBeanMetadata)
    secondBeanMetadataType = recentType
    secondBeanMetadata = recentBeanMetadata
    recentBeanMetadataType = type
    recentBeanMetadata = metadata
    return metadata
}

internal fun DocumentMapperCore.createBeanMetadata(type: Class<*>): BeanMetadata {
    val accessors = LinkedHashMap<String, BeanPropertyAccessor>()
    val handled = HashSet<String>()
    val knownFields = LinkedHashSet<String>()

    for (property in beanProperties(type)) {
        handled.add(property.name)
        val metadata = documentProperty(type, property)
        knownFields.add(metadata.documentName)
        if (metadata.isIgnored()) {
            continue
        }
        val field = findField(type, property.name)
        val readMethod = property.readMethod
            ?.takeIf { !Modifier.isStatic(it.modifiers) && it.parameterCount == 0 }
        val writeMethod = property.writeMethod
            ?.takeIf { !Modifier.isStatic(it.modifiers) && it.parameterCount == 1 }

        readMethod?.isAccessible = true
        writeMethod?.isAccessible = true
        field?.isAccessible = true
        val getter: java.util.function.Function<Any, Any?>? = when {
            readMethod != null -> BeanAccessorFactory.getter(readMethod) ?: java.util.function.Function<Any, Any?> { bean -> invoke(readMethod, bean) }
            field != null && !Modifier.isStatic(field.modifiers) && !field.isSynthetic ->
                BeanAccessorFactory.fieldGetter(field) ?: java.util.function.Function<Any, Any?> { bean -> readField(field, bean) }

            else -> null
        }
        val setter: java.util.function.BiConsumer<Any, Any?>? = when {
            writeMethod != null -> BeanAccessorFactory.setter(writeMethod)
                ?: java.util.function.BiConsumer<Any, Any?> { bean, value ->
                    invoke(writeMethod, bean, value)
                }

            field != null &&
                !Modifier.isStatic(field.modifiers) &&
                !Modifier.isFinal(field.modifiers) &&
                !field.isSynthetic ->
                BeanAccessorFactory.fieldSetter(field)
                    ?: java.util.function.BiConsumer<Any, Any?> { bean, value ->
                        writeField(field, bean, value)
                    }

            else -> null
        }
        if (getter == null && setter == null) {
            continue
        }
        val valueType = writeMethod?.genericParameterTypes?.firstOrNull()
            ?: field?.genericType
            ?: property.propertyType
        accessors[property.name] = BeanPropertyAccessor(metadata, getter, setter, valueType)
    }

    // JavaBeans Introspector 不识别 record 组件：组件访问器是 `name()` 而不是
    // `getName()`，字段是私有 final。这里按 record 组件补充只读访问器。
    for (component in JavaRecordSupportLoader.components(type)) {
        if (component.name in handled) {
            continue
        }
        handled.add(component.name)
        val field = findField(type, component.name)
        val metadata = documentProperty(
            type,
            component.name,
            listOfNotNull(component.accessor, field, component.element),
            component.type,
        )
        knownFields.add(metadata.documentName)
        if (metadata.isIgnored()) {
            continue
        }
        val getter: java.util.function.Function<Any, Any?> = BeanAccessorFactory.getter(component.accessor)
            ?: java.util.function.Function<Any, Any?> { bean -> invoke(component.accessor, bean) }
        accessors[component.name] = BeanPropertyAccessor(metadata, getter, null, component.type)
    }

    for (field in type.fields) {
        if (Modifier.isStatic(field.modifiers) ||
            field.isSynthetic ||
            field.name in handled
        ) {
            continue
        }
        val metadata = documentProperty(type, field)
        knownFields.add(metadata.documentName)
        if (metadata.isIgnored()) {
            continue
        }
        field.isAccessible = true
        val setter: ((Any, Any?) -> Unit)? =
            if (Modifier.isFinal(field.modifiers)) {
                null
            } else {
                { bean, value -> writeField(field, bean, value) }
            }
        accessors[field.name] = BeanPropertyAccessor(
            metadata,
            { bean -> readField(field, bean) },
            setter,
            field.genericType,
        )
    }

    // Builder 模式常用 `setXxx` 返回 Builder 自身（流式 setter），JavaBeans
    // Introspector 只识别返回 void 的 setter，这里补充这类属性的写访问器。
    for (method in type.methods) {
        if (Modifier.isStatic(method.modifiers) ||
            method.isSynthetic ||
            method.isBridge ||
            method.parameterCount != 1 ||
            method.returnType == java.lang.Void.TYPE
        ) {
            continue
        }
        val name = method.name
        if (name.length <= 3 || !name.startsWith("set") || !name[3].isUpperCase()) {
            continue
        }
        val propertyName = Introspector.decapitalize(name.substring(3))
        if (propertyName in handled) {
            continue
        }
        handled.add(propertyName)
        val field = findField(type, propertyName)
        val valueType = method.genericParameterTypes[0]
        val metadata = documentProperty(
            type,
            propertyName,
            listOfNotNull(method, field),
            valueType,
        )
        knownFields.add(metadata.documentName)
        if (metadata.isIgnored()) {
            continue
        }
        method.isAccessible = true
        val setter: java.util.function.BiConsumer<Any, Any?> = BeanAccessorFactory.setter(method)
            ?: java.util.function.BiConsumer<Any, Any?> { bean, value ->
                invoke(method, bean, value)
            }
        accessors[propertyName] = BeanPropertyAccessor(metadata, null, setter, valueType)
    }

    val creator = beanCreator(type)
    val writerPlans = accessors.values
        .filter { it.canRead }
        .map { accessor ->
            val property = accessor.metadata
            val serializer = propertySerializer(property)
            BeanWriterPlan(
                accessor,
                property,
                serializedDocumentName(creator, property),
                resolveIncludePolicy(property, type),
                serializer,
                beanWriteKind(accessor, serializer),
            )
        }
    return BeanMetadata(accessors.values.toList(), knownFields, creator, writerPlans)
}

internal fun DocumentMapperCore.readField(field: Field, bean: Any): Any? = try {
    field.get(bean)
} catch (e: Exception) {
    throw DocumentSerializationException("Cannot read field ${field.name}", e)
}

internal fun DocumentMapperCore.writeField(field: Field, bean: Any, value: Any?) {
    try {
        field.set(bean, value)
    } catch (e: Exception) {
        throw DocumentSerializationException("Cannot write field ${field.name}", e)
    }
}

internal fun DocumentMapperCore.findField(type: Class<*>, name: String): Field? {
    var current: Class<*>? = type
    while (current != null && current != Any::class.java) {
        try {
            return current.getDeclaredField(name)
        } catch (_: NoSuchFieldException) {
            current = current.superclass
        }
    }
    return null
}
