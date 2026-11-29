# mingli-document-all

全部可发布模块的聚合依赖。

## Maven

```kotlin
implementation("com.mingliqiye.document:mingli-document-all:2.6.0")
```

## 内容

```text
annotation / exception / core / schema / schema-registry / validation
jdbc / jpa / jpa-hibernate
serialization / serialization-kotlin / record-support
codegen / openapi
11 个 format-* 模块
```

## 说明

- 本模块不包含实现代码，只提供依赖聚合与 JPMS `requires transitive`。
- 聚合依赖中包含 `record-support`（JDK 17+）与 `jpa-hibernate`（运行期 JDK 11+），
  因此该 artifact 的完整 classpath 需要 JDK 17+；只需要 JDK 8 能力时请按需引用具体模块。
- `codegen-test` 是测试夹具，不纳入聚合依赖。
