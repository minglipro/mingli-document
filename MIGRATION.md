# 从 1.x 迁移到 2.8.2

## 2.8.2

2.8.2 变更：

```text
修复 JDK 17+ 强封装下 JDK 类型字段（URI/Path/File/URL/Duration/Optional 等）序列化崩溃
反射访问不可访问成员时安全降级，不再抛 InaccessibleObjectException
HttpMessageConverter 不再接管 Resource/InputStream/File/Path/URI/URL
修复 JDK 25 下 format-xml 默认元素深度限制问题
没有公开 API 变化
```

## 2.8.1

2.8.1 变更：

```text
spring-boot4 增加 Spring 配置元数据
IDE 可自动补全 document.config.* 与格式专属配置
没有公开 API 与运行时行为变化
```

## 2.8.0

2.8.0 变更：

```text
新增 @DocumentBeanCodec 与 KSP 纯代码生成
新增 spring-boot4 模块（JDK 17）
新增 document.config.* 与 document.config.<format>.* Spring 配置
格式 ConfigBuilder 新增 baseConfig(DocumentMapperConfig)
Spring / 格式依赖以 compileOnly 发布
没有移除既有公开 API
```

## 2.7.1

2.7.1 变更：

```text
CBOR / Smile / benchmarks 的 Jackson 依赖统一到 2.23.0
没有公开 API 变化
```

## 2.7.0

2.7.0 变更：

```text
新增 contract 模块，annotation 只保留注解
DocumentMapperApi / DocumentMapper 按方向与职责拆分
serialization-kotlin 改名为 kotlin-module（Kotlin 包名不变）
```

## 2.6.0

2.6.0 新增：

```text
11 个格式配置项与行为补全
XML type 默认不输出，null 默认 xsi:nil，空元素可配置
```

## 2.5.1

2.5.1 修复：

```text
YAML / JSON 的 NUMBER / BOOLEAN 标量映射到 String 属性时按文本转换
例如 name: 666 -> "666"
```

## 2.5.0

2.5.0 在 2.4.0 基础上新增：

```text
record-support 模块（JDK 17+）
JavaRecordSupport SPI + ServiceLoader
format-json jlink 镜像
jlink 依赖 alias-for 1.0.5 / mingli-exception 1.1.2-Final
Hibernate/JPA 剩余映射细节
native-image CI
```

行为变更：

```text
record 映射需要额外引入 record-support（JDK 17+）
未引入时按普通 Bean 处理
```

## 2.4.0

2.4.0 在 2.3.0 基础上新增：

```text
jpa-hibernate 模块
JPA 高级映射与 Hibernate Map/多态
Avro logical type
XML/Properties/TOML/CSV maxDepth
21 个显式 MR-JAR module-info
DeserializationFeature / @DocumentNaming / @DocumentInclude
对象映射便捷 API
reified 扩展迁移到 kotlin-module
```

API 向后兼容；Gitea CI 与 Maven Central 发布已放弃。

## 2.3.0

2.3.0 在 2.2.0 基础上新增：

```text
jpa 模块（JPA / Hibernate 实体注解映射）
annotation/exception/core/schema/schema-registry 的显式 MR-JAR module-info
GraalVM Native Image 实测
```

API 向后兼容；Maven Central 发布暂缓。

## 2.2.0

2.2.0 在 2.1.0 基础上新增：

```text
jdbc 模块
TOML 注释保留 API
JPMS Automatic-Module-Name
GraalVM Native Image 配置
```

API 向后兼容；Maven Central 发布暂缓。

## 2.1.0

2.1.0 在 2.0.0 基础上新增：

```text
JSON Lines / JSON 数组 / CSV 逐行流式 Bean 映射
ByteArrayPool 缓冲池与 BinaryNode.ofShared 零拷贝
schema-registry 模块
validation 模块
DocumentBeanValidator 扩展点
```

API 向后兼容；新增模块需要显式引入。

## 2.0.0

2.0.0 汇总 1.3.0 之后的能力，API 总体兼容：

```text
新增 codegen 模块（KSP）
新增 DocumentRuntimeCodecFactory
新增 DocumentAccessorCodegen
新增 DocumentCodecSourceGenerator
新增 JQF / Jazzer / fuzzContinuous
新增原生 Token Reader 与 Schubfach
```

需要 Kotlin 编译期代码生成时，额外引入 `codegen` 并应用 KSP 插件。

## 1.5.0

1.5.0 保持 1.4.0 API 兼容，新增 fuzz 工具链：

```text
Jazzer 目标
fuzzJazzer Gradle 任务
fuzzContinuous Gradle 任务
```

无需迁移。

## 1.4.0

1.4.0 保持 1.3.0 API 兼容，新增能力默认关闭或内部生效：

```text
CSV / Properties / TOML / YAML / XML 原生 Token Reader
JSON Schubfach Double 格式化
fuzzContinuous
YAML maxAliases
```

无需迁移。

## 1.3.0

1.3.0 保持 1.2.0 API 兼容，新增能力默认关闭：

```text
IonConfig.preserveTypes
CborConfig.preserveTags
maxStringLength
YAML maxAliases
CSV 原生 Token Reader（内部路径）
```

无需迁移；需要时显式开启即可。

## 1.2.0

1.2.0 保持 1.1.0 API 兼容，新增能力默认关闭：

```text
Protobuf maxDepth
Avro maxDepth
Ion maxDepth
YAML maxDepth
XML maxDepth
remoteReferenceResolver
```

无需迁移；需要时显式开启即可。

## Maven 坐标

请统一升级：

```kotlin
implementation(platform("com.mingliqiye.document:mingli-document-bom:2.0.0"))
```

或者手动把版本从 `1.0.0` 改为 `2.0.0`。

## 转换器接口改名

```text
JsonConverter      -> DocumentBaseConverter
JsonSerializer     -> DocumentBaseSerializer
JsonDeserializer   -> DocumentBaseDeserializer
```

旧代码：

```kotlin
import com.mingliqiye.document.serialization.JsonConverter

class MoneyConverter : JsonConverter<Money> {
    // ...
}
```

新代码：

```kotlin
import com.mingliqiye.document.serialization.DocumentBaseConverter

class MoneyConverter : DocumentBaseConverter<Money> {
    // ...
}
```

## @DocumentConverter 泛型收紧

旧版本：

```kotlin
@DocumentConverter(MySerializer::class)
```

如果 `MySerializer` 只实现单向序列化或反序列化，新版本需要改用：

```kotlin
@DocumentSerializer(MySerializer::class)
```

或：

```kotlin
@DocumentDeserializer(MyDeserializer::class)
```

`@DocumentConverter` 只接受双向 `DocumentBaseConverter`。

## 注解模块依赖

`serialization` 现在通过 `api` 暴露 `annotation`：

```text
contract 模块是 DocumentBaseSerializer/Deserializer 的父类型
```

使用 Gradle/Maven 正常传递依赖即可，不需要额外声明。

## 新增能力（不需要迁移）

以下能力默认关闭或保持兼容，不迁移也不影响原行为：

```text
writeReferences       默认 false
resolveReferences     默认 false
maxInputSize          默认 0（不限制）
maxNodeDepth          默认 0（不限制）
maxNodeCount          默认 0（不限制）
atomicFileWrite       默认 false
createParentDirectories 默认 false
```

字段命名策略默认仍是 `AS_IS`。

## 文件/流 API

1.1.0 新增：

```kotlin
mapper.parse(file, User::class.java)
mapper.format(user, file)
mapper.parse(inputStream, User::class.java)
mapper.format(user, outputStream)
```

旧代码继续可用。

## 参考

- [CHANGELOG](CHANGELOG.md)
- [README](README.md)
- [模块文档](README.md#项目结构)
