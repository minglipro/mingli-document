# contract

格式无关的公共契约模块。

## Maven 坐标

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

## 职责

- 只包含公共接口，不包含注解、实现、第三方依赖。
- 注解仍保留在 `annotation` 模块；`annotation` 通过 `api` 依赖本模块。
- `serialization` 的同名接口继承本模块标记。
- `DocumentEnum<T>` 用于枚举自定义文档值，详见「序列化」与「注解」章节。

## 依赖方向

```text
contract
   ▲
annotation
   ▲
serialization
```

## JPMS

```text
module com.mingliqiye.document.contract
  exports com.mingliqiye.document.contract
```
