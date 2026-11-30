# spring-boot4

Spring Boot 4 / Spring Framework 7 的文本格式 `HttpMessageConverter` 适配器。

- 坐标：`com.mingliqiye.document:spring-boot4`
- 测试版本：`2.8.0-SNAPSHOT`
- 包名：`com.mingliqiye.document.spring.boot4.autoconfigure`
- 目标字节码：JDK 17
- JPMS 模块：`com.mingliqiye.document.spring.boot4`
- 自动配置：`META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`

## 支持的格式

| 格式 | Mapper | 自动配置 |
|---|---|---|
| JSON | `JsonMapper` | `DocumentJsonMapperAutoConfiguration` |
| XML | `XmlMapper` | `DocumentXmlMapperAutoConfiguration` |
| YAML | `YamlMapper` | `DocumentYamlMapperAutoConfiguration` |
| TOML | `TomlMapper` | `DocumentTomlMapperAutoConfiguration` |
| CSV | `CsvMapper` | `DocumentCsvMapperAutoConfiguration` |
| Properties | `PropertiesMapper` | `DocumentPropertiesMapperAutoConfiguration` |

二进制格式（CBOR / Smile / Avro / Protobuf / Ion Binary）不在此模块自动配置。

## 媒体类型

| 格式 | MediaType |
|---|---|
| JSON | `application/json`、`application/*+json` |
| XML | `application/xml`、`text/xml`、`application/*+xml` |
| YAML | `application/yaml`、`text/yaml`、`application/x-yaml`、`text/x-yaml` |
| TOML | `application/toml`、`text/toml`、`application/x-toml` |
| CSV | `text/csv`、`application/csv` |
| Properties | `application/x-java-properties`、`text/x-java-properties` |

所有转换器都实现 `GenericHttpMessageConverter`，支持泛型目标类型。

## 自动配置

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

每个格式自动配置创建对应 Mapper Bean：

```text
documentJsonMapper
documentXmlMapper
documentYamlMapper
documentTomlMapper
documentCsvMapper
documentPropertiesMapper
```

并通过 `WebMvcConfigurer` 注册 `DocumentHttpMessageConverter`。

只有 classpath 上存在对应格式模块时才会注册。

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

## 通用 Mapper 配置

所有文本格式共用 `document.config.*`：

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

配置类：

```text
DocumentConfigProperties
```

字段级转换器、多态子类型、远程引用解析器等无法通过 YAML 表达的配置，通过
`DocumentBuilder` 扩展。

## 各格式专属配置

公共配置：

```text
document.config.*
```

各格式在公共配置之外还有自己的配置段：

```yaml
document:
  config:
    json:
      pretty: true
      allow-comments: true
      duplicate-key-policy: last-wins
      max-depth: 512
    xml:
      root-name: root
      attribute-prefix: "@"
      namespace-aware: true
      max-depth: 512
    yaml:
      pretty: true
      indent: 2
      max-aliases: 50
      allow-custom-tags: false
      allow-duplicate-keys: false
    toml:
      max-depth: 512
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
      max-depth: 512
```

对应配置类：

| 格式 | 配置类 | 配置前缀 |
|---|---|---|
| JSON | `DocumentJsonConfigProperties` | `document.config.json` |
| XML | `DocumentXmlConfigProperties` | `document.config.xml` |
| YAML | `DocumentYamlConfigProperties` | `document.config.yaml` |
| TOML | `DocumentTomlConfigProperties` | `document.config.toml` |
| CSV | `DocumentCsvConfigProperties` | `document.config.csv` |
| Properties | `DocumentPropertiesConfigProperties` | `document.config.properties` |

配置优先级：

```text
document.config.*
  -> document.config.<format>.*
  -> DocumentBuilder
  -> 自定义 Mapper Bean
```

CSV 的复杂 `CsvSchema` 不通过 YAML 绑定，仍通过自定义 `CsvMapper` Bean 配置。

## 自定义 Mapper

```kotlin
@Configuration
class DocumentMapperConfiguration {

    @Bean
    fun documentBuilder(): DocumentBuilder = DocumentBuilder { builder, config ->
        builder.addModule(MyDocumentModule())
    }
}
```

多个 `DocumentBuilder` 按 Spring `Ordered` 顺序执行。

## 依赖

以下依赖在 `spring-boot4` 中都是 `compileOnly`：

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

业务项目按需添加：

```kotlin
implementation("com.mingliqiye.document.format:yaml:2.8.0-SNAPSHOT")
implementation("com.mingliqiye.document.format:toml:2.8.0-SNAPSHOT")
implementation("com.mingliqiye.document.format:csv:2.8.0-SNAPSHOT")
implementation("com.mingliqiye.document.format:properties:2.8.0-SNAPSHOT")
```

需要 Kotlin data class / value class / Kotlin object 支持时添加：

```kotlin
implementation("com.mingliqiye.document:kotlin-module:2.8.0-SNAPSHOT")
```

存在 `kotlin-module` 时，`DocumentKotlinAutoConfiguration` 会自动注册
`kotlinModule()` 到所有文本格式 Mapper。

## 请求示例

```kotlin
@RestController
class UserController {

    @PostMapping("/users")
    fun create(@RequestBody user: User): User = user
}
```

```http
POST /users
Content-Type: application/yaml

name: 小于
age: 18
```

## 已知限制

- WebFlux 未适配，只支持 Spring MVC 服务端。
- `ByteArray` 请求/响应体不经过该转换器。
- CSV 默认 Mapper 不支持任意 Bean 的固定 Schema；需要固定列顺序时自行声明
  `CsvMapper`。
- 模块名以 `boot4` 结尾，javac 会提示模块名末端数字警告，不影响构建。
