package com.mingliqiye.document.codegen.test

import com.mingliqiye.document.annotation.DocumentBeanCodec
import com.mingliqiye.document.annotation.DocumentTypeInfo
import com.mingliqiye.document.annotation.DocumentTypeName

/**
 * 验证 sealed 多态纯生成。
 */
@DocumentBeanCodec
@DocumentTypeInfo(property = "kind")
public sealed class GeneratedAnimal {

    @DocumentTypeName("cat")
    public data class Cat(val name: String) : GeneratedAnimal()

    @DocumentTypeName("dog")
    public data class Dog(val age: Int) : GeneratedAnimal()
}
