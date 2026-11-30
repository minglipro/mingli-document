# spring-boot4

Spring Boot 4 / Spring Framework 7 适配器，提供基于 `JsonMapper` / `XmlMapper` 的
`HttpMessageConverter`。

## 坐标

测试版本：

```kotlin
implementation("com.mingliqiye.document:spring-boot4:2.8.0-SNAPSHOT")
```

`format-json` / `format-xml` 是**编译时可选依赖**，不会由本模块自动带入。
按需添加：

```kotlin
implementation("com.mingliqiye.document.format:json:2.8.0-SNAPSHOT")
implementation("com.mingliqiye.document.format:xml:2.8.0-SNAPSHOT")
```

同时需要 Spring Boot 4 Web：

```kotlin
implementation("org.springframework.boot:spring-boot-starter-web:4.2.0")
```

## 自动配置

模块包含：

```text
META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports
```

Spring Boot 4 启动时自动注册：

- `DocumentJsonMapperAutoConfiguration`
- `DocumentXmlMapperAutoConfiguration`
- `DocumentHttpMessageConverter`（JSON / XML）
- `JsonWebMvcConfigurer`
- `XmlWebMvcConfigurer`

可通过配置关闭：

```yaml
mingli:
  document:
    http:
      enabled: false
```

## 媒体类型

```text
application/json
application/*+json
application/xml
text/xml
application/*+xml
```

JSON 使用 `JsonMapper`，XML 使用 `XmlMapper`，支持 Bean、泛型、Node 与现有
`DocumentMapper` 配置。

## 自定义 Mapper

声明 `DocumentBuilder` Bean：

```kotlin
@Configuration
class DocumentMapperConfiguration {

    @Bean
    fun documentBuilder(): DocumentBuilder = DocumentBuilder { builder, _ ->
        builder.addModule(MyDocumentModule())
    }
}
```

多个 `DocumentBuilder` 按 Spring `Ordered` 顺序执行。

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

`spring-boot4` 的以下依赖都是 `compileOnly`，由业务项目的 Spring Boot / 格式模块提供：

```text
format-json
format-xml
kotlin-module（可选）
spring-web
spring-webmvc
spring-boot-autoconfigure
```

引入 `kotlin-module` 后，`DocumentKotlinAutoConfiguration` 会自动把
`kotlinModule()` 注册到 JSON/XML Mapper，支持 data class、value class、Kotlin object
等类型；未引入时自动配置不生效。

JSON/XML 自动配置通过 `@ConditionalOnClass` 判断对应 `JsonMapper` / `XmlMapper`
是否存在；未引入的格式不会注册转换器。

Spring Boot 4 基线为 JDK 17；本模块不进入 `jdk8-all`。

## 限制

- WebFlux 未适配，只支持 Spring MVC 服务端。
- `ByteArray` 请求/响应体不经过该转换器。
- 适配模块依赖当前仓库 Kotlin 2.0 编译器，使用 `-Xskip-metadata-version-check`；
  Spring Boot 4 业务项目建议 Kotlin 2.2+。
