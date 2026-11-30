package com.mingliqiye.document.codegen.test

import com.mingliqiye.document.core.DocumentTypeReference
import com.mingliqiye.document.core.Node
import com.mingliqiye.document.core.StringNode
import com.mingliqiye.document.serialization.DeserializationContext
import com.mingliqiye.document.serialization.DocumentBaseConverter
import com.mingliqiye.document.serialization.SerializationContext

public data class GeneratedMoney(
    val cents: Long,
)

/**
 * 验证字段级自定义转换器。
 */
public class GeneratedMoneyConverter : DocumentBaseConverter<GeneratedMoney> {

    override fun getType(): DocumentTypeReference<GeneratedMoney> = DocumentTypeReference.of(GeneratedMoney::class.java)

    override fun serialize(value: GeneratedMoney, context: SerializationContext): Node = StringNode.of(value.cents.toString())

    override fun deserialize(node: Node, context: DeserializationContext): GeneratedMoney? = node.asString().toLongOrNull()?.let { GeneratedMoney(it) }
}
