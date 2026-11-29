package com.mingliqiye.document.jdk8.all

/**
 * `mingli-document-jdk8-all` 聚合模块标记。
 *
 * 只聚合 JDK 8 可用的模块，不包含 ORM、Jakarta Validation、record 反射支持等
 * 需要更高 JDK 的模块。
 */
public object MingliDocumentJdk8All {

    /** 聚合 artifact 的坐标。 */
    public const val COORDINATE: String = "com.mingliqiye.document:mingli-document-jdk8-all"
}
