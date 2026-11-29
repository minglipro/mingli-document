# mingli-document-all

全部可发布模块的聚合依赖。

## Maven 坐标

```kotlin
implementation("com.mingliqiye.document:mingli-document-all:2.7.0")
```

## 聚合内容

```text
contract / annotation / exception / core / schema / schema-registry / validation
jdbc / jpa / jpa-hibernate
serialization / kotlin-module / record-support
codegen / openapi
11 个 format-* 模块
```

## 说明

- 本模块不含解析/映射实现，只提供依赖聚合、`MingliDocumentAll` 标记与 JPMS
  `requires transitive`。
- 聚合依赖包含 `record-support`（JDK 17+）与 `jpa-hibernate`（运行期 JDK 11+），
  因此完整 classpath 的运行期要求是 **JDK 17+**；只需要 JDK 8 能力时，请按需引用具体模块。
- `codegen-test` 是测试夹具，不在聚合依赖中。
- BOM 已收录 `mingli-document-all`，可只写版本。

## 模块描述

```text
com.mingliqiye.document.all
  exports com.mingliqiye.document.all
  requires transitive 全部 26 个可发布模块
```
