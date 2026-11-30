package com.mingliqiye.document.codegen.test

import com.mingliqiye.document.annotation.DocumentBeanCodec

/**
 * 验证相互递归 Bean 的生成。
 */
@DocumentBeanCodec
public data class GeneratedA(
    val name: String,
    val b: GeneratedB?,
)

public data class GeneratedB(
    val value: Int,
    val a: GeneratedA?,
)
