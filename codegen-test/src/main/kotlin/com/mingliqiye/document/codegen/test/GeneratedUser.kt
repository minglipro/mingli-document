package com.mingliqiye.document.codegen.test

import com.mingliqiye.document.annotation.DocumentBeanCodec
import com.mingliqiye.document.annotation.DocumentConverter
import com.mingliqiye.document.annotation.DocumentInclude
import com.mingliqiye.document.annotation.DocumentIncludePolicy
import com.mingliqiye.document.annotation.DocumentName
import com.mingliqiye.document.annotation.DocumentNaming
import com.mingliqiye.document.annotation.DocumentNamingStrategy

/**
 * 验证 `@DocumentBeanCodec` 的标量 data class 生成路径。
 */
@DocumentBeanCodec
@DocumentNaming(DocumentNamingStrategy.SnakeCaseStrategy)
@DocumentInclude(DocumentIncludePolicy.NON_NULL)
public data class GeneratedUser(
    val id: Int,
    @DocumentName("user_name")
    val name: String,
    val active: Boolean,
    val score: Double,
    val nickname: String?,
    val tags: List<String>,
    val status: GeneratedStatus,
    val address: GeneratedAddress,
    val attributes: Map<String, String>,
    val displayName: String,
    @field:DocumentConverter(GeneratedMoneyConverter::class)
    val balance: GeneratedMoney,
    val wrapper: GeneratedWrapper<String>,
    val metrics: Map<Int, String>,
)

public data class GeneratedAddress(
    val city: String,
)

public data class GeneratedWrapper<T>(
    val value: T,
)

public enum class GeneratedStatus {
    ACTIVE,
    DISABLED,
}
