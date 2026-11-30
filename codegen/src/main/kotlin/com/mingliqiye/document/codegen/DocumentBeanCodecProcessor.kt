package com.mingliqiye.document.codegen

import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.Dependencies
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.processing.SymbolProcessor
import com.google.devtools.ksp.symbol.KSAnnotated
import com.google.devtools.ksp.symbol.KSAnnotation
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSFile
import com.google.devtools.ksp.symbol.KSType
import com.google.devtools.ksp.symbol.KSTypeParameter
import com.google.devtools.ksp.symbol.Modifier
import com.google.devtools.ksp.validate
import java.io.IOException

/**
 * `@DocumentBeanCodec` 的 KSP 处理器。
 *
 * 当前阶段生成标量 data class 的纯 Node serializer/deserializer；
 * 嵌套、集合、泛型与自定义 converter 会在后续类型模型中扩展。
 */
public class DocumentBeanCodecProcessor(
    private val codeGenerator: CodeGenerator,
    private val logger: KSPLogger,
) : SymbolProcessor {

    private val sources = LinkedHashMap<String, KSFile>()
    private val generated = HashSet<String>()
    private val converterNames = LinkedHashSet<String>()
    private var moduleName: String = ""
    private var rootType: String = ""

    override fun process(resolver: Resolver): List<KSAnnotated> {
        val deferred = mutableListOf<KSAnnotated>()
        for (symbol in resolver.getSymbolsWithAnnotation(ANNOTATION)) {
            if (!symbol.validate()) {
                deferred += symbol
                continue
            }
            val declaration = symbol as? KSClassDeclaration
            if (declaration == null || declaration.classKind != com.google.devtools.ksp.symbol.ClassKind.CLASS) {
                logger.error("@DocumentBeanCodec can only be applied to Kotlin classes.", symbol)
                continue
            }
            val sealed = declaration.modifiers.contains(Modifier.SEALED)
            if (!sealed && !declaration.modifiers.contains(Modifier.DATA)) {
                logger.error("@DocumentBeanCodec requires a Kotlin data class or sealed class.", declaration)
                continue
            }
            val qualifiedName = declaration.qualifiedName?.asString() ?: continue
            if (!accessible(declaration)) {
                logger.error("@DocumentBeanCodec requires a public class: $qualifiedName.", declaration)
                continue
            }
            if (sealed) {
                val spec = polymorphicSpec(declaration, qualifiedName) ?: continue
                val converterFq = "${spec.converterPackage}.${spec.converterName}"
                if (!generated.add(converterFq)) {
                    logger.error("Duplicate generated converter for $qualifiedName.", declaration)
                    continue
                }
                val annotation = declaration.annotation(ANNOTATION)
                val configuredModule = annotation?.string("moduleName").orEmpty()
                if (configuredModule.isNotBlank()) {
                    if (moduleName.isNotBlank() && moduleName != configuredModule) {
                        logger.error("Conflicting @DocumentBeanCodec moduleName values.", declaration)
                        continue
                    }
                    moduleName = configuredModule
                }
                converterNames += converterFq
                declaration.containingFile?.let { sources[qualifiedName] = it }
                writePolymorphic(spec, declaration)
                continue
            }
            val parameters = declaration.primaryConstructor?.parameters ?: emptyList()
            if (parameters.isEmpty()) {
                logger.error("@DocumentBeanCodec class $qualifiedName must have constructor properties.", declaration)
                continue
            }
            rootType = qualifiedName
            val fields = buildFields(declaration, mutableSetOf(qualifiedName))
            if (fields == null) {
                logger.error(
                    "@DocumentBeanCodec class $qualifiedName contains unsupported fields for pure code generation.",
                    declaration,
                )
                continue
            }
            val spec = beanSpec(declaration, qualifiedName, fields)
            if (!generated.add("${spec.converterPackage}.${spec.converterName}")) {
                logger.error("Duplicate generated converter for $qualifiedName.", declaration)
                continue
            }
            val annotation = declaration.annotations.firstOrNull {
                it.annotationType.resolve().declaration.qualifiedName?.asString() == ANNOTATION
            }
            val configuredModule = annotation?.string("moduleName").orEmpty()
            if (configuredModule.isNotBlank()) {
                if (moduleName.isNotBlank() && moduleName != configuredModule) {
                    logger.error("Conflicting @DocumentBeanCodec moduleName values.", declaration)
                    continue
                }
                moduleName = configuredModule
            }
            converterNames += "${spec.converterPackage}.${spec.converterName}"
            declaration.containingFile?.let { sources[qualifiedName] = it }
            write(spec, declaration)
        }
        return deferred
    }

    override fun finish() {
        if (converterNames.isEmpty()) {
            return
        }
        val targetName = moduleName.ifBlank { "GeneratedBeanDocumentModule" }
        val targetPackage = DocumentCodegenDefaults.PACKAGE
        val source = buildString {
            appendLine("// Generated by mingli-document KSP codegen. Do not edit.")
            appendLine("@file:Suppress(\"unused\", \"ktlint:standard:no-unused-imports\", \"ktlint:standard:backing-property-naming\", \"ktlint:standard:function-signature\", \"ktlint:standard:statement-wrapping\", \"ktlint:standard:indent\", \"ktlint:standard:trailing-comma-on-call-site\", \"ktlint:standard:function-naming\")")
            appendLine()
            appendLine("package $targetPackage")
            appendLine()
            appendLine("import com.mingliqiye.document.serialization.DocumentModule")
            appendLine("import com.mingliqiye.document.serialization.ModuleSetupContext")
            appendLine()
            appendLine("public class $targetName : DocumentModule {")
            appendLine()
            appendLine("    override val moduleName: String = \"$targetName\"")
            appendLine()
            appendLine("    override fun setupModule(context: ModuleSetupContext) {")
            for (converter in converterNames.sorted()) {
                appendLine("        context.addConverter($converter())")
            }
            appendLine("    }")
            appendLine("}")
        }
        val dependencies = Dependencies(true, *sources.values.toTypedArray())
        try {
            codeGenerator.createNewFile(dependencies, targetPackage, targetName).use {
                it.write(source.toByteArray(Charsets.UTF_8))
            }
        } catch (e: IOException) {
            logger.error("Failed to generate $targetPackage.$targetName: ${e.message}")
        }
    }

    private fun polymorphicSpec(
        declaration: KSClassDeclaration,
        qualifiedName: String,
    ): PolymorphicSpec? {
        val annotation = declaration.annotation(ANNOTATION) ?: return null
        val converterPackage = annotation.string("converterPackage").ifBlank { DocumentCodegenDefaults.PACKAGE }
        val converterName = annotation.string("converterName")
            .ifBlank { "${declaration.simpleName.asString()}DocumentConverter" }
        val typeProperty = declaration.annotation(DOCUMENT_TYPE_INFO)?.string("property")?.ifBlank { null } ?: "type"
        val subclasses = declaration.declarations
            .filterIsInstance<KSClassDeclaration>()
            .mapNotNull { subclass ->
                val subclassName = subclass.qualifiedName?.asString() ?: return@mapNotNull null
                val typeName = subclass.annotation(DOCUMENT_TYPE_NAME)?.string("value")?.ifBlank { null }
                if (typeName == null) {
                    logger.error("Sealed subclass $subclassName of $qualifiedName requires @DocumentTypeName.", subclass)
                    return@mapNotNull null
                }
                val fields = buildFields(subclass, mutableSetOf(subclassName)) ?: return@mapNotNull null
                PolySubclass(subclassName, typeName, fields)
            }
            .toList()
        if (subclasses.isEmpty()) {
            logger.error("Sealed @DocumentBeanCodec class $qualifiedName has no supported nested subclasses.", declaration)
            return null
        }
        return PolymorphicSpec(qualifiedName, converterPackage, converterName, typeProperty, subclasses)
    }

    private fun writePolymorphic(spec: PolymorphicSpec, declaration: KSClassDeclaration) {
        val source = buildString {
            appendLine("// Generated by mingli-document KSP codegen. Do not edit.")
            appendLine("@file:Suppress(\"unused\", \"ktlint:standard:no-unused-imports\", \"ktlint:standard:backing-property-naming\", \"ktlint:standard:function-signature\", \"ktlint:standard:statement-wrapping\", \"ktlint:standard:indent\", \"ktlint:standard:trailing-comma-on-call-site\", \"ktlint:standard:function-naming\")")
            appendLine()
            appendLine("package ${spec.converterPackage}")
            appendLine()
            appendLine("import com.mingliqiye.document.core.BooleanNode")
            appendLine("import com.mingliqiye.document.core.DocumentTypeReference")
            appendLine("import com.mingliqiye.document.core.Node")
            appendLine("import com.mingliqiye.document.core.NullNode")
            appendLine("import com.mingliqiye.document.core.NumberNode")
            appendLine("import com.mingliqiye.document.core.ObjectNode")
            appendLine("import com.mingliqiye.document.core.StringNode")
            appendLine("import com.mingliqiye.document.serialization.DeserializationContext")
            appendLine("import com.mingliqiye.document.serialization.DocumentBaseConverter")
            appendLine("import com.mingliqiye.document.serialization.SerializationContext")
            appendLine("import com.mingliqiye.document.serialization.exception.DocumentSerializationException")
            appendLine("import java.util.IdentityHashMap")
            appendLine()
            appendLine("public class ${spec.converterName} : DocumentBaseConverter<${spec.baseQualifiedName}> {")
            appendLine()
            appendLine("    private val __seen = ThreadLocal.withInitial { IdentityHashMap<Any, Boolean>() }")
            appendLine()
            appendLine("    override fun getType(): DocumentTypeReference<${spec.baseQualifiedName}> =")
            appendLine("        DocumentTypeReference.of(${spec.baseQualifiedName}::class.java)")
            appendLine()
            appendLine("    override fun serialize(value: ${spec.baseQualifiedName}, context: SerializationContext): Node {")
            appendLine("        val __seenValues = __seen.get()")
            appendLine("        if (__seenValues.put(value, true) != null) {")
            appendLine("            throw DocumentSerializationException(\"Circular reference detected: \" + value.javaClass.name)")
            appendLine("        }")
            appendLine("        try {")
            appendLine("            val __fields = linkedMapOf<String, Node>()")
            appendLine("            __fields[\"${spec.typeProperty}\"] = when (value) {")
            for (subclass in spec.subclasses) {
                appendLine("                is ${subclass.qualifiedName} -> StringNode.of(\"${subclass.typeName}\")")
            }
            appendLine("                else -> throw DocumentSerializationException(\"Unsupported subclass: \" + value.javaClass.name)")
            appendLine("            }")
            appendLine("            when (value) {")
            for (subclass in spec.subclasses) {
                appendLine("                is ${subclass.qualifiedName} -> {")
                for (field in subclass.fields) {
                    val expr = "value.${field.name}"
                    appendLine("                    __fields[\"${field.documentName}\"] = ${serialize(field, expr)}")
                }
                appendLine("                }")
            }
            appendLine("            }")
            appendLine("            return ObjectNode.from(__fields)")
            appendLine("        } finally {")
            appendLine("            __seenValues.remove(value)")
            appendLine("            if (__seenValues.isEmpty()) { __seen.remove() }")
            appendLine("        }")
            appendLine("    }")
            appendLine()
            appendLine("    override fun deserialize(node: Node, context: DeserializationContext): ${spec.baseQualifiedName}? {")
            appendLine("        val obj = node.asObject()")
            appendLine("        return when (obj[\"${spec.typeProperty}\"]?.asString()) {")
            for (subclass in spec.subclasses) {
                appendLine("            \"${subclass.typeName}\" -> ${subclass.qualifiedName}(")
                for (field in subclass.fields) {
                    appendLine("                ${field.name} = ${deserializeAt(field)},")
                }
                appendLine("            )")
            }
            appendLine("            else -> null")
            appendLine("        }")
            appendLine("    }")
            appendLine("}")
        }
        val file = declaration.containingFile
        val dependencies = if (file == null) Dependencies(true) else Dependencies(false, file)
        try {
            codeGenerator.createNewFile(dependencies, spec.converterPackage, spec.converterName).use {
                it.write(source.toByteArray(Charsets.UTF_8))
            }
        } catch (e: IOException) {
            logger.error("Failed to generate ${spec.converterPackage}.${spec.converterName}: ${e.message}", declaration)
        }
    }

    private fun deserializeAt(field: BeanField): String = deserializeType(field.type, "obj[\"${field.documentName}\"]", field.nullable)

    private fun beanSpec(
        declaration: KSClassDeclaration,
        qualifiedName: String,
        fields: List<BeanField>,
    ): BeanSpec {
        val annotation = declaration.annotations.firstOrNull {
            it.annotationType.resolve().declaration.qualifiedName?.asString() == ANNOTATION
        } ?: error("annotation disappeared")
        val packageName = annotation.string("converterPackage").ifBlank { DocumentCodegenDefaults.PACKAGE }
        val converterName = annotation.string("converterName")
            .ifBlank { "${declaration.simpleName.asString()}DocumentConverter" }
        return BeanSpec(qualifiedName, packageName, converterName, fields)
    }

    private fun write(spec: BeanSpec, declaration: KSClassDeclaration) {
        val source = buildString {
            appendLine("// Generated by mingli-document KSP codegen. Do not edit.")
            appendLine("@file:Suppress(\"unused\", \"ktlint:standard:no-unused-imports\", \"ktlint:standard:backing-property-naming\", \"ktlint:standard:function-signature\", \"ktlint:standard:statement-wrapping\", \"ktlint:standard:indent\", \"ktlint:standard:trailing-comma-on-call-site\", \"ktlint:standard:function-naming\")")
            appendLine()
            appendLine("package ${spec.converterPackage}")
            appendLine()
            appendLine("import com.mingliqiye.document.core.ArrayNode")
            appendLine("import com.mingliqiye.document.core.BooleanNode")
            appendLine("import com.mingliqiye.document.core.DocumentTypeReference")
            appendLine("import com.mingliqiye.document.core.Node")
            appendLine("import com.mingliqiye.document.core.NullNode")
            appendLine("import com.mingliqiye.document.core.NumberNode")
            appendLine("import com.mingliqiye.document.core.ObjectNode")
            appendLine("import com.mingliqiye.document.core.StringNode")
            appendLine("import com.mingliqiye.document.serialization.DeserializationContext")
            appendLine("import com.mingliqiye.document.serialization.DocumentBaseConverter")
            appendLine("import com.mingliqiye.document.serialization.SerializationContext")
            appendLine("import com.mingliqiye.document.serialization.exception.DocumentSerializationException")
            appendLine("import java.util.IdentityHashMap")
            appendLine()
            appendLine("public class ${spec.converterName} : DocumentBaseConverter<${spec.beanQualifiedName}> {")
            appendLine()
            appendLine("    override fun getType(): DocumentTypeReference<${spec.beanQualifiedName}> =")
            appendLine("        DocumentTypeReference.of(${spec.beanQualifiedName}::class.java)")
            appendLine()
            appendLine("    private val __seen = ThreadLocal.withInitial { IdentityHashMap<Any, Boolean>() }")
            appendLine()
            appendLine("    override fun serialize(value: ${spec.beanQualifiedName}, context: SerializationContext): Node {")
            appendLine("        val __seenValues = __seen.get()")
            appendLine("        if (__seenValues.put(value, true) != null) {")
            appendLine("            throw DocumentSerializationException(\"Circular reference detected: \" + value.javaClass.name)")
            appendLine("        }")
            appendLine("        try {")
            appendLine("        val __fields = linkedMapOf<String, Node>()")
            for (field in spec.fields) {
                val expression = "value.${field.name}"
                val condition = includeCondition(field, expression)
                if (condition != null) {
                    appendLine("        $condition {")
                }
                appendLine("            __fields[\"${field.documentName}\"] = ${serialize(field, expression)}")
                if (condition != null) {
                    appendLine("        }")
                }
            }
            appendLine("        return ObjectNode.from(__fields)")
            appendLine("        } finally {")
            appendLine("            __seenValues.remove(value)")
            appendLine("            if (__seenValues.isEmpty()) {")
            appendLine("                __seen.remove()")
            appendLine("            }")
            appendLine("        }")
            appendLine("    }")
            appendLine()
            appendLine("    override fun deserialize(node: Node, context: DeserializationContext): ${spec.beanQualifiedName}? {")
            appendLine("        val obj = node.asObject()")
            appendLine("        return ${spec.beanQualifiedName}(")
            spec.fields.forEachIndexed { index, field ->
                val comma = if (index == spec.fields.lastIndex) "" else ","
                appendLine("            ${field.name} = ${deserialize(field)}$comma")
            }
            appendLine("        )")
            appendLine("    }")
            appendLine()
            appendLine("    private fun __includeNonEmpty(value: Any?): Boolean = when (value) {")
            appendLine("        null -> false")
            appendLine("        is CharSequence -> value.isNotEmpty()")
            appendLine("        is Collection<*> -> value.isNotEmpty()")
            appendLine("        is Map<*, *> -> value.isNotEmpty()")
            appendLine("        is ByteArray -> value.isNotEmpty()")
            appendLine("        is Array<*> -> value.isNotEmpty()")
            appendLine("        else -> true")
            appendLine("    }")
            appendLine("}")
        }
        val file = declaration.containingFile
        val dependencies = if (file == null) Dependencies(true) else Dependencies(false, file)
        try {
            codeGenerator.createNewFile(dependencies, spec.converterPackage, spec.converterName).use {
                it.write(source.toByteArray(Charsets.UTF_8))
            }
        } catch (e: IOException) {
            logger.error("Failed to generate ${spec.converterPackage}.${spec.converterName}: ${e.message}", declaration)
        }
    }

    private fun buildFields(
        declaration: KSClassDeclaration,
        seen: MutableSet<String>,
        substitutions: Map<String, KSType> = emptyMap(),
    ): List<BeanField>? {
        val parameters = declaration.primaryConstructor?.parameters ?: return null
        if (parameters.isEmpty()) {
            return null
        }
        val classNaming = declaration.annotation(DOCUMENT_NAMING)?.enumEntry("value")
            ?.let { namingStrategy(it) }
        val classInclude = declaration.annotation(DOCUMENT_INCLUDE)?.enumEntry("value")
            ?.let { includePolicy(it) }
        val properties = declaration.getAllProperties().associateBy { it.simpleName.asString() }
        val fields = mutableListOf<BeanField>()
        for (parameter in parameters) {
            val name = parameter.name?.asString() ?: return null
            val property = properties[name]
            fun annotation(qualifiedName: String): KSAnnotation? = parameter.annotation(qualifiedName) ?: property?.annotation(qualifiedName)
            val type = parameter.type.resolve()
            val fieldType = fieldType(type, seen, substitutions) ?: return null
            val explicitName = annotation(DOCUMENT_NAME)?.string("value")?.ifBlank { null }
            val fieldNaming = annotation(DOCUMENT_NAMING)?.enumEntry("value")
                ?.let { namingStrategy(it) }
            val documentName = explicitName
                ?: (fieldNaming ?: classNaming)?.let { translate(name, it) }
                ?: name
            val fieldInclude = annotation(DOCUMENT_INCLUDE)?.enumEntry("value")
                ?.let { includePolicy(it) }
            val serializer = annotation(DOCUMENT_SERIALIZER)?.converterReference("value")
                ?: annotation(DOCUMENT_CONVERTER)?.converterReference("value")
            val deserializer = annotation(DOCUMENT_DESERIALIZER)?.converterReference("value")
                ?: annotation(DOCUMENT_CONVERTER)?.converterReference("value")
            fields += BeanField(
                name,
                documentName,
                fieldType,
                type.isMarkedNullable,
                fieldInclude ?: classInclude,
                serializer,
                deserializer,
            )
        }
        return fields
    }

    private fun serialize(field: BeanField, expression: String): String {
        field.serializer?.let { converter ->
            val call = "$converter.serialize($expression, context)"
            return if (field.nullable) "($expression?.let { $call } ?: NullNode.INSTANCE)" else call
        }
        return serializeType(field.type, expression, field.nullable)
    }

    private fun serializeType(type: FieldType, expression: String, nullable: Boolean): String {
        if (type is FieldType.BeanType && type.recursive && nullable) {
            return "($expression?.let { this.serialize(it, context) } ?: NullNode.INSTANCE)"
        }
        val base = when (type) {
            is FieldType.Scalar -> when (type.kind) {
                ScalarKind.INT, ScalarKind.LONG, ScalarKind.SHORT, ScalarKind.BYTE,
                ScalarKind.FLOAT, ScalarKind.DOUBLE,
                -> "NumberNode.of($expression)"
                ScalarKind.BOOLEAN -> "BooleanNode.of($expression)"
                ScalarKind.STRING -> "StringNode.of($expression)"
            }

            is FieldType.EnumType -> "StringNode.of($expression.name)"
            is FieldType.ListType ->
                "ArrayNode.from($expression.map { __item -> " +
                    serializeType(type.element, "__item", false) + " })"
            is FieldType.MapType ->
                "ObjectNode.from($expression.entries.associate { __entry -> " +
                    keySerialize(type.key, "__entry.key") + " to " +
                    serializeType(type.value, "__entry.value", false) + " })"
            is FieldType.BeanType -> if (type.recursive) {
                "this.serialize($expression, context)"
            } else {
                serializeBeanType(type, expression)
            }
        }
        return if (nullable) "($expression?.let { $base } ?: NullNode.INSTANCE)" else base
    }

    private fun serializeBeanType(type: FieldType.BeanType, expression: String): String = buildString {
        append("run { val __fields = linkedMapOf<String, Node>(); ")
        for (field in type.fields) {
            val valueExpression = "$expression.${field.name}"
            val serialized = serializeType(field.type, valueExpression, field.nullable)
            val condition = includeCondition(field, valueExpression)
            if (condition != null) {
                append(condition).append(" { ")
            }
            append("__fields[\"${field.documentName}\"] = ").append(serialized).append("; ")
            if (condition != null) {
                append("} ")
            }
        }
        append("ObjectNode.from(__fields) }")
    }

    private fun includeCondition(field: BeanField, expression: String): String? = when (field.include) {
        IncludePolicy.NON_NULL -> if (field.nullable) "if ($expression != null)" else null
        IncludePolicy.NON_EMPTY -> "if (__includeNonEmpty($expression))"
        IncludePolicy.ALWAYS, null -> null
    }

    private fun deserialize(field: BeanField): String {
        val node = "obj[\"${field.documentName}\"]"
        field.deserializer?.let { converter ->
            return if (field.nullable) {
                val call = "$converter.deserialize(it, context)"
                "$node?.takeUnless { it.isNull }?.let { $call }"
            } else {
                val call = "$converter.deserialize(($node ?: return null), context)"
                "($call ?: return null)"
            }
        }
        return deserializeType(field.type, node, field.nullable)
    }

    private fun deserializeType(type: FieldType, node: String, nullable: Boolean): String {
        val base = when (type) {
            is FieldType.Scalar -> when (type.kind) {
                ScalarKind.INT -> "$node.asNumber().toInt()"
                ScalarKind.LONG -> "$node.asNumber().toLong()"
                ScalarKind.SHORT -> "$node.asNumber().toShort()"
                ScalarKind.BYTE -> "$node.asNumber().toByte()"
                ScalarKind.FLOAT -> "$node.asNumber().toFloat()"
                ScalarKind.DOUBLE -> "$node.asNumber().toDouble()"
                ScalarKind.BOOLEAN -> "$node.asBoolean()"
                ScalarKind.STRING -> "$node.asString()"
            }

            is FieldType.EnumType -> "${type.qualifiedName}.valueOf($node.asString())"
            is FieldType.ListType ->
                "$node.asArray().asList().map { __item -> " +
                    deserializeType(type.element, "__item", false) + " }"
            is FieldType.MapType ->
                "$node.asObject().entries().associate { __entry -> " +
                    keyDeserialize(type.key, "__entry.key") + " to " +
                    deserializeType(type.value, "__entry.value", false) + " }"
            is FieldType.BeanType -> if (type.recursive) {
                "this.deserialize($node, context)"
            } else {
                "$node.asObject().let { __obj -> ${type.qualifiedName}(" +
                    type.fields.joinToString(", ") { field ->
                        "${field.name} = " + deserializeType(field.type, "__obj[\"${field.documentName}\"]", field.nullable)
                    } + ") }"
            }
        }
        return if (nullable) {
            "$node?.takeUnless { it.isNull }?.let { ${base.replace(node, "it")} }"
        } else {
            "($node ?: return null).let { ${base.replace(node, "it")} }"
        }
    }

    private fun fieldType(
        type: KSType,
        seen: MutableSet<String>,
        substitutions: Map<String, KSType>,
    ): FieldType? {
        val declaration = type.declaration
        if (declaration is KSTypeParameter) {
            val actual = substitutions[declaration.name.asString()] ?: return null
            return fieldType(actual, seen, substitutions)
        }
        val typeName = declaration.qualifiedName?.asString() ?: return null
        scalarKind(typeName)?.let { return FieldType.Scalar(it) }
        val classDeclaration = declaration as? KSClassDeclaration
        if (classDeclaration != null &&
            classDeclaration.classKind == com.google.devtools.ksp.symbol.ClassKind.ENUM_CLASS
        ) {
            return FieldType.EnumType(typeName)
        }
        if (typeName == "kotlin.collections.List" || typeName == "kotlin.collections.MutableList") {
            val element = type.arguments.firstOrNull()?.type?.resolve() ?: return null
            val elementType = fieldType(element, seen, substitutions) ?: return null
            return FieldType.ListType(elementType)
        }
        if (typeName == "kotlin.collections.Map" || typeName == "kotlin.collections.MutableMap") {
            val keyType = type.arguments.getOrNull(0)?.type?.resolve() ?: return null
            val key = fieldType(keyType, seen, substitutions) ?: return null
            if (!isSupportedKey(key)) {
                return null
            }
            val valueType = type.arguments.getOrNull(1)?.type?.resolve() ?: return null
            val value = fieldType(valueType, seen, substitutions) ?: return null
            return FieldType.MapType(key, value)
        }
        if (classDeclaration != null &&
            classDeclaration.classKind == com.google.devtools.ksp.symbol.ClassKind.CLASS &&
            classDeclaration.modifiers.contains(Modifier.DATA)
        ) {
            if (seen.contains(typeName)) {
                return if (typeName == rootType) {
                    FieldType.BeanType(typeName, emptyList(), recursive = true)
                } else {
                    null
                }
            }
            seen.add(typeName)
            val parameters = classDeclaration.typeParameters.map { it.name.asString() }
            val arguments = type.arguments.mapNotNull { it.type?.resolve() }
            val nestedSubstitutions = if (parameters.isEmpty() || arguments.isEmpty()) {
                substitutions
            } else {
                substitutions + parameters.zip(arguments).toMap()
            }
            val fields = buildFields(classDeclaration, seen, nestedSubstitutions) ?: return null
            seen.remove(typeName)
            return FieldType.BeanType(typeName, fields)
        }
        return null
    }

    private fun isSupportedKey(type: FieldType): Boolean = when (type) {
        is FieldType.EnumType -> true
        is FieldType.Scalar -> when (type.kind) {
            ScalarKind.STRING, ScalarKind.INT, ScalarKind.LONG, ScalarKind.SHORT,
            ScalarKind.BYTE, ScalarKind.BOOLEAN,
            -> true

            else -> false
        }

        else -> false
    }

    private fun keySerialize(type: FieldType, expression: String): String = when (type) {
        is FieldType.Scalar -> when (type.kind) {
            ScalarKind.STRING -> expression
            else -> "$expression.toString()"
        }

        is FieldType.EnumType -> "$expression.name"
        else -> error("unsupported map key")
    }

    private fun keyDeserialize(type: FieldType, expression: String): String = when (type) {
        is FieldType.Scalar -> when (type.kind) {
            ScalarKind.INT -> "$expression.toInt()"
            ScalarKind.LONG -> "$expression.toLong()"
            ScalarKind.SHORT -> "$expression.toShort()"
            ScalarKind.BYTE -> "$expression.toByte()"
            ScalarKind.BOOLEAN -> "$expression.toBooleanStrict()"
            ScalarKind.STRING -> expression
            else -> error("unsupported map key")
        }

        is FieldType.EnumType -> "${type.qualifiedName}.valueOf($expression)"
        else -> error("unsupported map key")
    }

    private fun scalarKind(typeName: String): ScalarKind? = when (typeName) {
        "kotlin.Int", "java.lang.Integer" -> ScalarKind.INT
        "kotlin.Long", "java.lang.Long" -> ScalarKind.LONG
        "kotlin.Short", "java.lang.Short" -> ScalarKind.SHORT
        "kotlin.Byte", "java.lang.Byte" -> ScalarKind.BYTE
        "kotlin.Float", "java.lang.Float" -> ScalarKind.FLOAT
        "kotlin.Double", "java.lang.Double" -> ScalarKind.DOUBLE
        "kotlin.Boolean", "java.lang.Boolean" -> ScalarKind.BOOLEAN
        "kotlin.String", "java.lang.String" -> ScalarKind.STRING
        else -> null
    }

    private fun KSAnnotated.annotation(qualifiedName: String): KSAnnotation? = annotations.firstOrNull {
        it.annotationType.resolve().declaration.qualifiedName?.asString() == qualifiedName
    }

    private fun KSAnnotation.enumEntry(name: String): String? {
        val value = arguments.firstOrNull { it.name?.asString() == name }?.value ?: return null
        return when (value) {
            is KSType -> value.declaration.simpleName.asString()
            is com.google.devtools.ksp.symbol.KSDeclaration -> value.simpleName.asString()
            else -> value.toString().substringAfterLast('.')
        }
    }

    private fun KSAnnotation.converterReference(name: String): String? {
        val value = arguments.firstOrNull { it.name?.asString() == name }?.value ?: return null
        val type = value as? KSType ?: return null
        val declaration = type.declaration
        val qualifiedName = declaration.qualifiedName?.asString() ?: return null
        val objectKind = (declaration as? KSClassDeclaration)?.classKind ==
            com.google.devtools.ksp.symbol.ClassKind.OBJECT
        return if (objectKind) qualifiedName else "$qualifiedName()"
    }

    private fun includePolicy(value: String): IncludePolicy? = when (value) {
        "ALWAYS" -> IncludePolicy.ALWAYS
        "NON_NULL" -> IncludePolicy.NON_NULL
        "NON_EMPTY" -> IncludePolicy.NON_EMPTY
        else -> null
    }

    private fun namingStrategy(value: String): NamingStrategy? = when (value) {
        "AsIsStrategy" -> NamingStrategy.AS_IS
        "SnakeCaseStrategy" -> NamingStrategy.SNAKE_CASE
        "KebabCaseStrategy" -> NamingStrategy.KEBAB_CASE
        "UpperCamelStrategy" -> NamingStrategy.UPPER_CAMEL
        "LowerCamelStrategy" -> NamingStrategy.LOWER_CAMEL
        else -> null
    }

    private fun translate(name: String, strategy: NamingStrategy): String = when (strategy) {
        NamingStrategy.AS_IS -> name
        NamingStrategy.SNAKE_CASE -> camelToSeparated(name, '_')
        NamingStrategy.KEBAB_CASE -> camelToSeparated(name, '-')
        NamingStrategy.UPPER_CAMEL -> splitWords(name).joinToString("") { word ->
            word.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        }

        NamingStrategy.LOWER_CAMEL -> {
            val upper = splitWords(name).joinToString("") { word ->
                word.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            }
            upper.replaceFirstChar { it.lowercase() }
        }
    }

    private fun camelToSeparated(name: String, separator: Char): String {
        val builder = StringBuilder(name.length + 8)
        name.forEachIndexed { index, ch ->
            if (ch.isUpperCase() && index > 0 && (name[index - 1].isLowerCase() || name[index - 1].isDigit())) {
                builder.append(separator)
            }
            builder.append(ch.lowercaseChar())
        }
        return builder.toString()
    }

    private fun splitWords(name: String): List<String> = name.split('_', '-', ' ').filter { it.isNotEmpty() }

    private fun accessible(declaration: KSClassDeclaration): Boolean {
        var current: KSClassDeclaration? = declaration
        while (current != null) {
            if (current.modifiers.any { it == Modifier.PRIVATE || it == Modifier.INTERNAL || it == Modifier.PROTECTED }) {
                return false
            }
            current = current.parentDeclaration as? KSClassDeclaration
        }
        return true
    }

    private fun KSAnnotation.string(name: String): String = arguments.firstOrNull { it.name?.asString() == name }?.value as? String ?: ""

    private data class BeanField(
        val name: String,
        val documentName: String,
        val type: FieldType,
        val nullable: Boolean,
        val include: IncludePolicy?,
        val serializer: String?,
        val deserializer: String?,
    )

    private data class PolySubclass(
        val qualifiedName: String,
        val typeName: String,
        val fields: List<BeanField>,
    )

    private data class PolymorphicSpec(
        val baseQualifiedName: String,
        val converterPackage: String,
        val converterName: String,
        val typeProperty: String,
        val subclasses: List<PolySubclass>,
    )

    private data class BeanSpec(
        val beanQualifiedName: String,
        val converterPackage: String,
        val converterName: String,
        val fields: List<BeanField>,
    )

    private sealed interface FieldType {
        data class Scalar(val kind: ScalarKind) : FieldType
        data class EnumType(val qualifiedName: String) : FieldType
        data class ListType(val element: FieldType) : FieldType
        data class MapType(val key: FieldType, val value: FieldType) : FieldType
        data class BeanType(
            val qualifiedName: String,
            val fields: List<BeanField>,
            val recursive: Boolean = false,
        ) : FieldType
    }

    private enum class ScalarKind { INT, LONG, SHORT, BYTE, FLOAT, DOUBLE, BOOLEAN, STRING }

    private enum class NamingStrategy { AS_IS, SNAKE_CASE, KEBAB_CASE, UPPER_CAMEL, LOWER_CAMEL }

    private enum class IncludePolicy { ALWAYS, NON_NULL, NON_EMPTY }

    private companion object {
        private const val ANNOTATION: String = "com.mingliqiye.document.annotation.DocumentBeanCodec"
        private const val DOCUMENT_NAME: String = "com.mingliqiye.document.annotation.DocumentName"
        private const val DOCUMENT_NAMING: String = "com.mingliqiye.document.annotation.DocumentNaming"
        private const val DOCUMENT_INCLUDE: String = "com.mingliqiye.document.annotation.DocumentInclude"
        private const val DOCUMENT_CONVERTER: String = "com.mingliqiye.document.annotation.DocumentConverter"
        private const val DOCUMENT_SERIALIZER: String = "com.mingliqiye.document.annotation.DocumentSerializer"
        private const val DOCUMENT_DESERIALIZER: String = "com.mingliqiye.document.annotation.DocumentDeserializer"
        private const val DOCUMENT_TYPE_INFO: String = "com.mingliqiye.document.annotation.DocumentTypeInfo"
        private const val DOCUMENT_TYPE_NAME: String = "com.mingliqiye.document.annotation.DocumentTypeName"
    }
}

/**
 * [DocumentBeanCodecProcessor] 的 KSP 注册入口。
 */
public class DocumentBeanCodecProcessorProvider : com.google.devtools.ksp.processing.SymbolProcessorProvider {

    override fun create(
        environment: com.google.devtools.ksp.processing.SymbolProcessorEnvironment,
    ): SymbolProcessor = DocumentBeanCodecProcessor(environment.codeGenerator, environment.logger)
}
