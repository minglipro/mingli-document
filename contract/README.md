# contract

格式无关的公共契约模块。

## Maven

```kotlin
implementation("com.mingliqiye.document:contract:2.7.0")
```

## 内容

```text
DocumentBaseConverter<T>
DocumentBaseSerializer<T>
DocumentBaseDeserializer<T>
DocumentEnum<T>
```

## 说明

- 本模块只有接口，没有注解、没有第三方依赖、没有序列化实现。
- 注解仍保留在 `annotation` 模块；`annotation` 依赖本模块来引用这些接口。
- `serialization` 的同名接口继承本模块标记，实际序列化/反序列化能力在 `serialization`。
- `DocumentEnum<T>` 用于枚举自定义文档值。
