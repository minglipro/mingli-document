package com.mingliqiye.document.all

/**
 * `mingli-document-all` 聚合模块标记。
 *
 * 本模块不包含解析/映射实现，只通过依赖与 JPMS `requires transitive` 聚合全部模块。
 */
public object MingliDocumentAll {

    /** 聚合 artifact 的坐标。 */
    public const val COORDINATE: String = "com.mingliqiye.document:mingli-document-all"
}
