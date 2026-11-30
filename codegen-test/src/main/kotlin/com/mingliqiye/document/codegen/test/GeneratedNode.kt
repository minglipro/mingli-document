package com.mingliqiye.document.codegen.test

import com.mingliqiye.document.annotation.DocumentBeanCodec

/**
 * 验证自引用 Bean 的生成和循环引用检测。
 */
@DocumentBeanCodec
public data class GeneratedNode(
    val value: String,
    var child: GeneratedNode?,
)
