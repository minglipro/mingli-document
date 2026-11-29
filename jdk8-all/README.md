# mingli-document-jdk8-all

JDK 8 可用的模块聚合依赖。

## Maven

```kotlin
implementation("com.mingliqiye.document:mingli-document-jdk8-all:2.6.0")
```

## 聚合内容

```text
annotation / exception / core / schema / schema-registry
jdbc / serialization / serialization-kotlin
codegen / openapi
11 个 format-* 模块
```

## 不包含

```text
jpa / jpa-hibernate     Jakarta Persistence 3.1 / Hibernate 6.5 运行期需要 JDK 11+
validation              Jakarta Validation 3.0 运行期需要 JDK 11+
record-support          JDK 17+ 字节码
```

需要 ORM、Bean Validation 或 record 支持时，请单独引用对应模块，或使用
`mingli-document-all`（JDK 17+）。

## 说明

- 本模块不含实现代码，只提供依赖聚合、`MingliDocumentJdk8All` 标记与 JPMS
  `requires transitive`。
- 主字节码与全部聚合模块保持 JDK 8。
- BOM 已收录 `mingli-document-jdk8-all`。
