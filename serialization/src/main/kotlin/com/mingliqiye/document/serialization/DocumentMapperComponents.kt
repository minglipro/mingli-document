package com.mingliqiye.document.serialization

import com.mingliqiye.document.core.Node

/**
 * [DocumentMapperCore] 的构造参数集合。
 *
 * 用一个内部数据类承载构造参数，让 [DocumentMapperCore] 与 [DocumentMapper] 共享同一组依赖，
 * 同时保持 [DocumentMapper] 的 protected 构造器签名单一入口。
 */
internal class DocumentMapperComponents(
    val formatName: String,
    val parseText: (String) -> Node,
    val writeText: (Node, Boolean) -> String,
    val serializers: Map<Class<*>, DocumentBaseSerializer<*>>,
    val deserializers: Map<Class<*>, DocumentBaseDeserializer<*>>,
    val objectInstantiator: ObjectInstantiator?,
    val propertyMetadataResolver: PropertyMetadataResolver?,
    val config: DocumentMapperConfig,
    val parseBytes: ((ByteArray) -> Node)? = null,
    val writeBytes: ((Node, Boolean) -> ByteArray)? = null,
)
