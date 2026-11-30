# spring-boot4

Spring Boot 4 / Spring Framework 7 的 JSON + XML `HttpMessageConverter` 适配器。

- 坐标：`com.mingliqiye.document:spring-boot4`
- 测试版本：`2.8.0-SNAPSHOT`
- 包名：`com.mingliqiye.document.spring.boot4`
- 目标字节码：JDK 17
- JPMS 模块：`com.mingliqiye.document.spring.boot4`
- 自动配置：`META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`

## 组件

| 组件 | 作用 |
|---|---|
| `DocumentJsonMapperAutoConfiguration` | 创建 `documentJsonMapper` Bean，注册 JSON MVC 配置器 |
| `DocumentXmlMapperAutoConfiguration` | 创建 `documentXmlMapper` Bean，注册 XML MVC 配置器 |
| `DocumentHttpMessageConverter` | 通用 Spring `HttpMessageConverter` |
| `JsonWebMvcConfigurer` | 把 JSON converter 加入 Spring MVC |
| `XmlWebMvcConfigurer` | 把 XML converter 加入 Spring MVC |
| `DocumentBuilder` | 业务自定义 Mapper Builder 的扩展点 |

## 媒体类型

JSON：

```text
application/json
application/*+json
```

XML：

```text
application/xml
text/xml
application/*+xml
```

JSON 使用 `JsonMapper`，XML 使用 `XmlMapper`，都实现 `GenericHttpMessageConverter`，支持泛型目标类型。

## 自动配置

Spring Boot 4 启动时自动读取：

```text
META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports
```

创建：

```text
documentJsonMapper -> JsonMapper
documentXmlMapper  -> XmlMapper
```

并注册两个 `WebMvcConfigurer`，通过 Boot 4 的
`HttpMessageConverters.ServerBuilder` 加入转换器。

关闭：

```yaml
mingli:
  document:
    http:
      enabled: false
```

> 当前实现通过自动配置类上的条件控制；如果应用中已经定义 `JsonMapper` /
> `XmlMapper` Bean，自动配置不会覆盖。

## 自定义 Mapper

声明 `DocumentBuilder` Bean：

```kotlin
@Configuration
class DocumentMapperConfiguration {

    @Bean
    fun documentBuilder(): DocumentBuilder = DocumentBuilder { builder, config ->
        // JSON/XML 自动配置各自调用；builder 实际类型为 JsonMapperBuilder / XmlMapperBuilder
        builder.addModule(MyDocumentModule())
    }
}
```

多个 `DocumentBuilder` 会按 Spring `Ordered` 顺序执行。

## 依赖选择

`spring-boot4` 只以 `compileOnly` 引用：

```text
format-json
format-xml
```

使用 JSON 时添加：

```kotlin
implementation("com.mingliqiye.document.format:json:2.8.0-SNAPSHOT")
```

使用 XML 时添加：

```kotlin
implementation("com.mingliqiye.document.format:xml:2.8.0-SNAPSHOT")
```

只引入一个格式时，对应 `@ConditionalOnClass` 只会注册该格式的转换器。

## 依赖说明

以下依赖在 `spring-boot4` 中都是 `compileOnly`，不会由适配模块传递：

```text
format-json
format-xml
kotlin-module（可选）
spring-web
spring-webmvc
spring-boot-autoconfigure
```

业务项目通过 Spring Boot 4 starter 和所需格式模块提供。

需要 Kotlin data class / value class / Kotlin object 支持时额外添加：

```kotlin
implementation("com.mingliqiye.document:kotlin-module:2.8.0-SNAPSHOT")
```

存在 `kotlin-module` 时，`DocumentKotlinAutoConfiguration` 会自动注册
`kotlinModule()` 到 JSON/XML Mapper。只引入
`format-json` 时只注册 JSON 转换器，只引入 `format-xml` 时只注册 XML 转换器。

## 请求示例

```kotlin
@RestController
class UserController {

    @PostMapping("/users")
    fun create(@RequestBody user: User): User = user
}
```

JSON：

```http
POST /users
Content-Type: application/json

{"name":"小于"}
```

XML：

```http
POST /users
Content-Type: application/xml

<user><name>小于</name></user>
```

## 依赖关系

```text
compileOnly:
  format-json
  format-xml

spring-boot4
```

Spring Boot 4 基线：

```text
JDK 17+
Spring Boot 4.2
Spring Framework 7.1
```

本模块不加入 `jdk8-all`。

## 已知限制

- 适配模块使用 `-Xskip-metadata-version-check` 兼容仓库 Kotlin 2.0 与
  Spring Boot 4 / Spring 7 的 Kotlin 元数据；实际 Spring Boot 4 项目建议使用 Kotlin 2.2+。
- 模块名以 `boot4` 结尾，javac 会提示模块名末端数字警告，不影响构建。
- 默认 `supports` 不接受 `ByteArray` 请求/响应体。
- 自动配置只注册 MVC 服务端转换器；WebFlux 需要单独适配。
