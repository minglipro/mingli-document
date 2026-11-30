# spring-boot4

Spring Boot 4 / Spring Framework 7 适配器，为所有文本格式提供
`HttpMessageConverter`：

```text
JSON
XML
YAML
TOML
CSV
Properties
```

二进制格式（CBOR / Smile / Avro / Protobuf / Ion Binary）不在此模块自动配置。

## 坐标

发布版本：

```kotlin
implementation("com.mingliqiye.document:spring-boot4:2.8.0")
implementation("org.springframework.boot:spring-boot-starter-web:4.2.0")
```

格式模块按需引入：

```kotlin
implementation("com.mingliqiye.document.format:json:2.8.0")
implementation("com.mingliqiye.document.format:xml:2.8.0")
implementation("com.mingliqiye.document.format:yaml:2.8.0")
implementation("com.mingliqiye.document.format:toml:2.8.0")
implementation("com.mingliqiye.document.format:csv:2.8.0")
implementation("com.mingliqiye.document.format:properties:2.8.0")
```

全部格式依赖都是 `compileOnly`，不会由适配模块传递。

## 自动配置

模块包含：

```text
META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports
```

自动注册：

```text
DocumentConfigAutoConfiguration
DocumentJsonMapperAutoConfiguration
DocumentXmlMapperAutoConfiguration
DocumentYamlMapperAutoConfiguration
DocumentTomlMapperAutoConfiguration
DocumentCsvMapperAutoConfiguration
DocumentPropertiesMapperAutoConfiguration
DocumentKotlinAutoConfiguration
```

每个格式自动配置创建：

```text
documentJsonMapper
documentXmlMapper
documentYamlMapper
documentTomlMapper
documentCsvMapper
documentPropertiesMapper
```

并通过对应的 `WebMvcConfigurer` 注册 `DocumentHttpMessageConverter`。

每个格式通过 `document.config.<format>.autoconfigure` 独立控制，默认 `true`：

```yaml
document:
  config:
    json:
      autoconfigure: false
    yaml:
      autoconfigure: false
    kotlin:
      autoconfigure: false
```

只有 classpath 上存在的格式模块才会创建 Bean 和转换器。

## 媒体类型

| 格式 | MediaType |
|---|---|
| JSON | `application/json`、`application/*+json` |
| XML | `application/xml`、`text/xml`、`application/*+xml` |
| YAML | `application/yaml`、`text/yaml`、`application/x-yaml`、`text/x-yaml` |
| TOML | `application/toml`、`text/toml`、`application/x-toml` |
| CSV | `text/csv`、`application/csv` |
| Properties | `application/x-java-properties`、`text/x-java-properties` |

## 通用 Mapper 配置 `document.config.*`

所有文本格式 Mapper 共用：

```yaml
document:
  config:
    missing-field-policy: keep-default
    fail-on-unknown-fields: false
    write-nulls: true
    naming-strategy: snake_case
    file-charset: UTF-8
    atomic-file-write: false
    create-parent-directories: false
    max-input-size: 0
    max-string-length: 0
    max-node-depth: 0
    max-node-count: 0
    resolve-references: false
    write-references: false
    deserialization-features:
      - FAIL_ON_NULL_FOR_PRIMITIVES
```

| 配置项 | 类型 | 默认值 |
|---|---|---|
| `missing-field-policy` | `MissingFieldPolicy` | `KEEP_DEFAULT` |
| `fail-on-unknown-fields` | `Boolean` | `false` |
| `write-nulls` | `Boolean` | `true` |
| `naming-strategy` | `PropertyNamingStrategy` | `AS_IS` |
| `file-charset` | `Charset` | `UTF-8` |
| `atomic-file-write` | `Boolean` | `false` |
| `create-parent-directories` | `Boolean` | `false` |
| `max-input-size` | `Long` | `0` |
| `max-string-length` | `Int` | `0` |
| `max-node-depth` | `Int` | `0` |
| `max-node-count` | `Long` | `0` |
| `resolve-references` | `Boolean` | `false` |
| `write-references` | `Boolean` | `false` |
| `deserialization-features` | `Set<DeserializationFeature>` | `[]` |

配置来自 `DocumentConfigProperties#toMapperConfig()`。

## 各格式专属配置

各格式在公共配置之外支持自己的配置段，未设置项保持该格式默认值：

```yaml
document:
  config:
    json:
      pretty: true
      allow-comments: true
      duplicate-key-policy: last-wins
      max-depth: 512
      read-features:
        - ALLOW_JAVA_COMMENTS
      write-features:
        - WRITE_ENUMS_USING_TO_STRING

    xml:
      root-name: root
      attribute-prefix: "@"
      namespace-aware: true
      namespace-mode: default
      max-depth: 512

    yaml:
      pretty: true
      indent: 2
      max-aliases: 50
      allow-custom-tags: false
      allow-duplicate-keys: false
      code-point-limit: 0
      line-width: 0

    toml:
      max-depth: 512
      orphan-comment-policy: preserve-at-end-of-table
      preserve-blank-lines: true
      trailing-newline: true

    csv:
      delimiter: ","
      header: true
      nested-mode: json
      max-depth: 512

    properties:
      path-separator: "."
      key-value-separator: "="
      line-ending: "\n"
      prefix: null
      max-depth: 512
```

对应配置类：

```text
DocumentJsonConfigProperties
DocumentXmlConfigProperties
DocumentYamlConfigProperties
DocumentTomlConfigProperties
DocumentCsvConfigProperties
DocumentPropertiesConfigProperties
```

格式专属配置会先合并公共 `document.config.*`，再执行 `DocumentBuilder` 扩展。

## 自定义 Mapper

通过 `DocumentBuilder` 扩展：

```kotlin
@Configuration
class DocumentMapperConfiguration {

    @Bean
    fun documentBuilder(): DocumentBuilder = DocumentBuilder { builder, config ->
        builder.addModule(MyDocumentModule())
    }
}
```

多个 `DocumentBuilder` 按 Spring `Ordered` 顺序执行，对所有已存在的格式 Mapper 生效。

## Kotlin 类型支持

添加：

```kotlin
implementation("com.mingliqiye.document:kotlin-module:2.8.0")
```

`DocumentKotlinAutoConfiguration` 会自动把 `kotlinModule()` 注册到所有文本格式
Mapper，支持 data class、value class、Kotlin object 等类型。

## 手动注册

不使用自动配置时：

```kotlin
@Configuration
class WebConfig : WebMvcConfigurer {

    override fun configureMessageConverters(builder: HttpMessageConverters.ServerBuilder) {
        builder.addCustomConverter(
            DocumentHttpMessageConverter(
                JsonMapper(),
                MediaType.APPLICATION_JSON,
                MediaType.parseMediaType("application/*+json"),
            ),
        )
    }
}
```

## 依赖

`spring-boot4` 的以下依赖均为 `compileOnly`：

```text
format-json
format-xml
format-yaml
format-toml
format-csv
format-properties
kotlin-module（可选）
spring-web
spring-webmvc
spring-boot-autoconfigure
```

业务项目通过 Spring Boot 4 starter 和所需格式模块提供。

Spring Boot 4 基线：

```text
JDK 17+
Spring Boot 4.2
Spring Framework 7.1
```

本模块不加入 `jdk8-all`。

## 配置元数据

模块内包含：

```text
META-INF/additional-spring-configuration-metadata.json
META-INF/spring-configuration-metadata.json
```

`additional-spring-configuration-metadata.json` 由本项目手写，构建时由
`spring-boot-configuration-processor` 合并到最终 `spring-configuration-metadata.json`。

它不参与运行时配置绑定，只用于：

```text
IDE 的 application.yml / application.properties 自动补全
配置项类型提示
默认值提示
枚举可选值提示
document.config.<format>.autoconfigure 开关提示
```

## 已知限制

- WebFlux 未适配，只支持 Spring MVC 服务端。
- `ByteArray` 请求/响应体不经过该转换器。
- CSV 默认 Mapper 不支持任意 Bean 的固定 Schema；需要固定列顺序时自行声明
  `CsvMapper` Bean 或使用 `CsvSchema`。
- 适配模块使用 `-Xskip-metadata-version-check` 兼容仓库 Kotlin 2.0 与 Spring 7
  的 Kotlin 元数据；实际 Spring Boot 4 项目建议使用 Kotlin 2.2+。
- 模块名以 `boot4` 结尾，javac 会提示模块名末端数字警告，不影响构建。


