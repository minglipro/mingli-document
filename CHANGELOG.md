# Changelog

## 2.8.2（2026-12-08）

### 修复

- 修复 JDK 17+ 强封装下，序列化含 `java.net.URI` 等 JDK 类型字段的 Bean 抛
  `InaccessibleObjectException`、并被包装为 `HttpMessageNotWritableException` 的问题
- 流式 `writeValue` 与 Node 树 `serializeValue` 两条写出路径对 JDK 类型（`URI` / `Path` /
  `File` / `URL` / `Duration` / `Optional` 等）按标量 `toString()` 输出；`Path` 因实现
  `Iterable`，在集合分支前单独处理
- Bean 元数据反射访问改为可失败探测：JDK 9+ 不再因无法访问的字段/访问器抛异常，
  JDK 8 回退原有行为
- `DocumentHttpMessageConverter` 不再接管 `Resource` / `InputStream` / `File` / `Path` /
  `URI` / `URL` 响应类型
- 修复 JDK 25 下 `format-xml` 因 JAXP 默认 `jdk.xml.maxElementDepth=100` 导致的解析失败

### 测试

- 全量构建 1950 tests 通过（JDK 8 / 17 / 21 / 25）

### 文档

- 更新版本坐标到 `2.8.2`

## 2.8.1（2026-11-30）

### 新增

- `spring-boot4` 增加 `additional-spring-configuration-metadata.json`
- 为 `document.config.*`、各格式专属配置和 `autoconfigure` 开关补充 IDE 自动补全元数据
- 增加 8 个配置分组、76 个配置项和 9 组枚举提示

### 变更

- 通过 `spring-boot-configuration-processor` 合并手写额外元数据到 `spring-configuration-metadata.json`

### 文档

- 说明配置元数据只用于 IDE 提示，不参与运行时绑定

## 2.8.0（2026-11-30）

### 新增

- 新增 `@DocumentBeanCodec`：KSP 编译期生成纯 Node serializer/deserializer
- 支持嵌套 Bean、List/Set、Map（含非 String key）、枚举、命名/Include、自定义 converter、嵌套泛型、sealed 多态、自引用/相互递归与循环检测
- 生成 `GeneratedBeanDocumentModule` 注册全部 Bean 转换器
- 新增 `spring-boot4` 模块：Spring Boot 4 / Spring Framework 7 文本格式 `HttpMessageConverter`
- 自动配置 JSON / XML / YAML / TOML / CSV / Properties Mapper 与 `WebMvcConfigurer`
- 新增 `document.config.*` 通用 Mapper 配置项与 `document.config.<format>.*` 格式专属配置项
- 每个格式支持 `document.config.<format>.autoconfigure` 独立开关，默认开启
- 支持 `DocumentBuilder` 扩展点
- 可选 `DocumentKotlinAutoConfiguration`：classpath 存在 `kotlin-module` 时自动注册 Kotlin 类型支持
- 格式模块 ConfigBuilder 新增 `baseConfig(DocumentMapperConfig)`，支持通用配置与格式专属配置合并

### 变更

- Spring / 格式依赖全部为 `compileOnly`，由业务项目按需提供
- 优化 Token 读取、Bean 元数据缓存、流式写出与 JSON 浮点格式化路径
- `codegen-test` 增加 KSP 生成转换器的完整集成测试

### 文档

- 新增 Spring Boot 4 适配文档与格式专属配置文档
- 更新版本坐标到 `2.8.0`，补充 JPMS、安装、格式与模块文档

## 2.7.1

### 变更

- CBOR / Smile / benchmarks 的 Jackson 依赖统一到 `2.23.0`

### 文档

- 修正 `core-concepts` 表格分隔行导致的列错位

## 2.7.0

### 新增

- 新增 `contract` 模块：承载 `DocumentBaseConverter/Serializer/Deserializer`、`DocumentEnum`
  等格式无关公共接口；`annotation` 只保留注解并通过 `api` 依赖 contract
- `DocumentMapperApi` 拆分为 `DocumentMapperSerializeApi` / `DocumentMapperDeserializeApi` /
  `DocumentMapperTextApi` / `DocumentMapperStreamApi` / `DocumentMapperParseApi` /
  `DocumentMapperFormatApi`，`DocumentMapper` 通过 `DocumentMapperApi` 继承全部拆分 API
- `DocumentMapper` 实现拆分为 `DocumentMapperCore` + `DocumentMapper`，节点/Bean 引擎按职责拆到
  多个 internal 文件；不再保留无意义的 Support 抽象层
- `DocumentEnum<T>`：枚举实现后使用 `getEnumValue()` 作为文档值，覆盖序列化、反序列化与 Map key
- `serialization-kotlin` 模块改名为 `kotlin-module`（artifactId / JPMS 模块名变更，Kotlin 包名
  `com.mingliqiye.document.serialization.kotlin` 保持不变）

## 2.6.0

### 新增

- 新增 `com.mingliqiye.document:mingli-document-all` 聚合模块，聚合全部 25 个可发布模块（JDK 17+）
- 新增 `com.mingliqiye.document:mingli-document-jdk8-all` 聚合模块，聚合 21 个 JDK 8 可用模块
- 11 个格式模块（JSON/YAML/XML/CSV/TOML/Properties/Ion/CBOR/Smile/Avro/Protobuf）配置项补齐：
  - 格式专属 Read/Write Feature 枚举、默认值、`enable/disable/configure`
  - 各格式 Config/ConfigBuilder 与 Mapper 配置接入
  - 公共 `DocumentMapperConfig` 便捷方法：命名、字符集、文件写入、限制、引用、Validator、反序列化特性
- CBOR 读取/写出特性与底层库升级
- YAML/CSV/TOML/Properties/Ion/Smile/Avro/Protobuf 专属配置矩阵与行为
- 全量测试 1909

### 变更

- XML 写出默认不再生成 `type="..."` 协议属性，输出更接近普通业务 XML；读取侧按
  元素结构/标量文本推断类型
- `XmlConfig` 新增 `typeAttributes(Boolean)`，默认 `false`；需要严格无损往返时设为 `true`
- 新增 `XmlReadFeature`：`EMPTY_ELEMENT_AS_NULL`（默认关闭）、`PROCESS_XSI_NIL`（默认开启）
- 新增 `XmlWriteFeature`：`WRITE_NULLS_AS_XSI_NIL`（默认开启）
- null 默认写为 `xsi:nil="true"` 并声明 `xmlns:xsi`；关闭后写空元素
- `<age/>` 默认读空字符串，开启 `EMPTY_ELEMENT_AS_NULL` 读 null
- `Node.toXmlString(...)` 增加 `typeAttributes` / `writeNullsAsXsiNil` 参数

### 说明

- 不输出 `type` 时，二进制、空容器、看起来像数字/布尔的字符串无法严格保真；
  需要协议保真时开启 `typeAttributes(true)`
- 各格式配置明细见对应 `docs/formats/*.md` 与模块 README

## 2.5.1

### 修复

- 把 YAML / JSON 等 Token 读取路径中的 `NUMBER` / `BOOLEAN` 标量映射到
  `String` 属性时按文本转换，不再抛 `Expected string ... but was NUMBER`
  （例如 `name: 666` 映射到 `name: String` 得到 `"666"`）

## 2.5.0

### 新增

- `record-support` 模块（JDK 17+）：Java record 反射访问独立成模块，提供
  `JavaRecordSupport` SPI 实现 `Jdk17RecordSupport`（直接使用 `Class.isRecord()` /
  `Class.getRecordComponents()` / `RecordComponent`），经 `META-INF/services` +
  `ServiceLoader` 接入
- `serialization` 新增公共 SPI：`JavaRecordSupport` / `JavaRecordComponentInfo`；内部
  `JavaRecordSupportLoader` 在 JDK 8-15 或找不到 provider 时安全降级（捕获
  `ServiceConfigurationError` / `LinkageError`）
- BOM 纳入 `record-support`
- `alias-for` 1.0.5 / `mingli-exception` 1.1.2-Final 提供显式 Module-Info
- native-image CI：`.github/workflows/native-image.yml`（GraalVM JDK 21 / Linux）
- 新增 `:format-json:jlinkImage`，`format-json` 依赖链可生成 JDK 17 jlink 镜像
- `format-json` 不再依赖 JSON Token 底层库 内部包：`Double` 写出改用 JDK
  `Double.toString`，module path 上不再需要 `--add-exports`
- JPMS：26 个可发布模块全部为显式 MR-JAR module-info（补齐
  kotlin-module / record-support / codegen / codegen-test / openapi）
- `jpa`：`@Convert(attributeName = "...")` 支持 `@Embedded`/`@EmbeddedId` 内部基本
  属性的点分路径覆盖（类级/属性级标注、`disableConversion` 覆盖、外层路径优先于
  嵌入类自身转换器与 autoApply；失效路径/类型不匹配抛 `JpaConfigException`）
- `jpa`：关系属性（`@ManyToOne`/`@OneToOne`/`@OneToMany`/`@ManyToMany`）上的显式
  `@Convert`：整个关联值按基本属性写/读（不展开关联、不受 `associationDepth` 限制）
- `jpa`：`@MapKeyJoinColumn`/`@MapKeyJoinColumns` 实体 Map 键：单主键与
  `@EmbeddedId`/`@IdClass` 复合主键的标识符文本（转义与规范文本、键冲突检测），
  公共 API `JpaDocumentMapper.entityKeyText` / `entityKeyFromText`
- `jpa-hibernate`：关系 `@Convert`、实体 Map 键解析为受管实例（`EntityManager.find`，
  找不到回退 detach）；`fromNode` 关联引用解析支持 `@EmbeddedId`/`@IdClass` 复合主键
  （`EntityManager.find` 使用复合 id 对象，单主键行为不变）
- 评估结论：`jpa` 不引入 classpath/package 扫描：autoApply 转换器与多态子类保持显式
  注册；README 说明原因（JDK 8/JPMS/确定性）与 Spring/ClassGraph 等替代接入方式

### 变更

- **Java record 支持改为可选模块**：`serialization` 不再内嵌 record 反射探测；JDK 17+
  应用需额外引入 `com.mingliqiye.document:record-support` 才能映射 record。未引入该模块
  或运行在 JDK 8-15 时按普通 Bean 处理（不再自动识别 record，行为与 2.0.0 之前一致）
- `serialization` 的 `module-info` 增加
  `uses com.mingliqiye.document.serialization.JavaRecordSupport`
- `serialization` 的 GraalVM 运行期初始化参数改为
  `JavaRecordSupportLoader`，并移除不再需要的 JDK record 反射条目
- `jpa` 元数据缓存由 `ConcurrentHashMap.computeIfAbsent` 改为可重入同步缓存，支持
  元数据构建期间的嵌套解析（嵌入类/实体 Map 键），避免 `Recursive update`

### 移除

- 删除 `:serialization:recordTest` 任务；record 映射测试迁移到 `:record-support:test`
  （JDK 17 工具链）
- 删除 `serialization` 内嵌的 record 反射实现（`JavaRecordSupport` 改为公共 SPI）
## 2.4.0

### 新增

- `jpa-hibernate` 模块：Hibernate 代理、懒加载、Session/EntityManager 集成
- JPA 高级映射：`@Convert` / autoApply 转换器、Map 关联、`@Inheritance` 多态
- Hibernate Map 关联与多态实体支持
- Avro 完整 logical type：date/time/timestamp/decimal/uuid/duration
- XML / Properties / TOML / CSV `maxDepth` 安全深度限制
- TOML 注释保留便捷 API：`TomlMapper.parseCommented` / `formatCommented`
- `serialization` / `jdbc` / `validation` / `jpa` 显式 MR-JAR `module-info`
- 11 个 `format-*` 与 `jpa-hibernate` 显式 MR-JAR `module-info`（显式模块累计 21 个）
- `alias-for` 升级 1.0.4（增加 `Automatic-Module-Name`）

### 反序列化与注解

- `DeserializationFeature` 开关：`FAIL_ON_NULL_FOR_PRIMITIVES`（默认关闭）
  - 开启后 `null` -> 基本类型（字段/构造参数/Builder/record/基本类型数组元素）
    抛 `DocumentSerializationException`
  - 关闭时保持基本类型默认值行为
- `@DocumentNaming` + `DocumentNamingStrategy`：类级/字段级命名策略覆盖
  - 优先级：`@DocumentName` > 字段级 > 类级 > 全局 `namingStrategy`
- `@DocumentInclude` + `DocumentIncludePolicy`：
  `ALWAYS` / `NON_NULL` / `NON_EMPTY` / `USE_DEFAULTS`
  - 优先级：字段级 > 类级 > 全局 `writeNulls`
- `DocumentMapperBuilder.propertyMetadataResolver(...)` 补齐 Builder 直接注册
- `DocumentModule` / `ModuleSetupContext` 注册优先级明确：
  模块注册覆盖 Builder 直接注册；后注册模块覆盖先注册模块；同名模块按
  `moduleName` 去重

### 对象映射 API

- 树 API：`readTree`（String / ByteArray / File / Path / InputStream / Reader）、
  `writeTree` / `writeTreeAsBytes`、`valueToTree`、`treeToValue`
- 值 API：`readValue`（六种来源 × `Class` / `DocumentTypeReference`）、
  `writeValueAsString` / `writeValueAsBytes`、`updateValue`、`convertValue`
- Reader / Writer：`readerFor`、`writer()`、`writerWithDefaultPrettyPrinter()`，
  返回 `DocumentObjectReader` / `DocumentObjectWriter`
- Kotlin reified 扩展迁移到 `kotlin-module`：
  `parse<T>` / `fromNode<T>` / `convert<T>` / `readerFor<T>`
  - `serialization` 保持纯 Java 可用，不包含 reified API

## 2.3.0

### 新增

- `jpa` 模块：JPA / Hibernate 实体注解映射，实体 ↔ Node
- 显式 `module-info` + Multi-Release JAR：annotation / exception / core / schema / schema-registry
- GraalVM Native Image 实测通过（GraalVM JDK21 + Windows SDK）

### JPMS

- JDK 8 继续使用 classpath
- JDK 9+ 使用 `META-INF/versions/9/module-info.class`
- 其余模块依赖 alias-for，仍为自动模块

## 2.2.0

### 新增

- `jdbc` 模块：ResultSet / PreparedStatement / 命名参数 / RowMapper
- `schema-registry` 模块
- `validation` 模块：Jakarta Bean Validation 集成
- TOML 注释保留：`TomlCommentedDocument` / 注释读写
- JPMS `Automatic-Module-Name`（全部可发布 jar）
- GraalVM Native Image 配置模板与 JVM smoke

### 说明

- Maven Central 实际发布暂缓（额度原因）
- GraalVM Native Image 构建需要 GraalVM JDK 17+

## 2.1.0

### 新增

- 大文件流式 Bean 映射：JSON Lines / NDJSON、JSON 顶层数组流式、CSV 逐行流式
- `ByteArrayPool` 缓冲池与 `BinaryNode.ofShared` 零拷贝
- CBOR 可配置缓冲池
- `schema-registry` 模块：内存 Schema Registry、版本/兼容性策略、远程 SPI
- `validation` 模块：Jakarta Bean Validation 集成
- `DocumentBeanValidator` 校验扩展点

## 2.0.0

### 新增

- KSP 编译期代码生成：`@DocumentEnumCodec`、枚举转换器、`DocumentModule`
- 运行期 Bean 编解码器：`DocumentRuntimeCodecFactory`
- Java record 支持（JDK 16+ 运行时）
- 只读属性与字段 merge/update
- CBOR sequence、Smile 多消息流
- Kotlin value class / sealed class
- CSV 嵌套结构 / 多级 Schema
- Protobuf extensions / group / MessageSet / proto3 语义
- Security baseline 与 SECURITY.md
- YAML 自定义 tag
- OpenAPI 3.0 生成模块
- Maven Central 发布配置
- 运行期属性访问器生成：`DocumentAccessorCodegen`
- 编译期源码生成器：`DocumentCodecSourceGenerator`
- JQF 9 格式覆盖率引导 fuzz + `fuzzJqf` 任务
- Jazzer 13 个覆盖率引导目标
- `fuzzContinuous` 持续随机 fuzz
- 全格式原生 Token Reader（XML 默认配置，其余配置回退）
- JSON Double Schubfach 最短格式化
- Ion 类型保真、CBOR tag 保真
- `maxStringLength`、YAML alias 限制
- Properties/TOML/CSV Token 深度校验

### 说明

- 2.0.0 汇总 1.3.0 之后本地 dev 能力
- 新增 `codegen` 模块；`codegen-test` 不参与发布
- 运行期/KSP 代码生成能力为本次大版本核心

## 1.5.0

### 新增

- 11 个 Jazzer 覆盖率引导 fuzz 目标
- Gradle `fuzzJazzer` 任务
- `fuzzContinuous` 持续随机 fuzz
- 本地 dev 能力统一发布

### 说明

- 1.5.0 与 1.4.0 API 兼容
- Jazzer 任务不在常规 build/test 中运行

## 1.4.0

### 新增

- 原生 Token Reader：CSV / Properties / TOML / YAML / XML（默认配置）
- JSON Double 使用 Schubfach 最短表示
- `fuzzContinuous` 持续随机 fuzz harness
- YAML `maxAliases` 配置
- XML 解析错误静默处理

### 说明

- 1.4.0 与 1.3.0 API 兼容
- 原生 Token 路径在非默认配置或 Node 限制存在时自动回退
- 本地 dev 能力统一发布为 1.4.0

## 1.3.0

### 新增

- Ion 可选类型保真：`IonConfig.preserveTypes`（timestamp / symbol / clob / blob）
- CBOR 可选 tag 保真：`CborConfig.preserveTags`
- Properties / TOML / CSV Token 路径深度校验
- CSV 原生 Token Reader
- `maxStringLength` Node 字符串长度限制
- YAML alias 扩张限制
- CBOR tag / Ion 类型保真畸形输入 fuzz 覆盖

### 说明

- 1.3.0 与 1.2.0 API 兼容
- 保真能力默认关闭
- 本地 dev 提交统一发布为 1.3.0

## 1.2.0

### 新增

- Protobuf 解析深度限制：`ProtobufMapper(..., maxDepth)`
- Avro 解析深度限制：`AvroWireReader(..., maxDepth)` / `config.maxNodeDepth`
- Ion 文本/二进制解析深度限制：`IonReader` / `IonBinaryReader`
- YAML 解析深度限制：SnakeYAML `nestingDepthLimit`
- XML DOM 解析深度限制
- 可插拔远程 `$ref`：`RemoteReferenceResolver`
- GitHub Actions CI 修复 `gradlew` 可执行权限

### 说明

- 远程 `$ref` 默认关闭，需要显式配置 resolver
- 所有深度限制默认 `0`，表示不限制
- 1.2.0 保持 1.1.0 API 兼容

## 1.1.0

### 新增

- File / Path / InputStream / OutputStream / Reader / Writer 快速读写 API
- 文本文件与流自定义 Charset
- 原子文件写入、自动创建父目录
- `maxInputSize`、`maxNodeDepth`、`maxNodeCount` 输入与 Node 树限制
- 字段命名策略：`SNAKE_CASE` / `KEBAB_CASE` / `UPPER_CAMEL` / `LOWER_CAMEL`
- 多态类型：`@DocumentTypeInfo`、`@DocumentTypeName`、子类型 registry
- 单向转换注解：`@DocumentSerializer`、`@DocumentDeserializer`
- 构造器注入：`@DocumentCreator`
- Builder 模式实例化：`@DocumentBuilder`、`@DocumentBuild`
- 对象引用：`writeReferences` 输出 `$ref`，`resolveReferences` 读取本地 `$ref`
- JSON Schema 常用 draft-07 子集与高级关键字
- XML `PRESERVE_ORDERED` 混合内容顺序保留
- Avro OCF codec：null / deflate / snappy，`appendContainer`
- CBOR canonical map key 排序
- CBOR / Smile 解析器深度限制
- JSON 紧凑模式纯字节写出
- 发布校验和、CycloneDX JSON SBOM、GitHub Actions release workflow

### 变更

- `JsonConverter` / `JsonSerializer` / `JsonDeserializer` 改名为 `DocumentBaseConverter` / `DocumentBaseSerializer` / `DocumentBaseDeserializer`
- `DocumentConverter.value` 收紧为 `KClass<out DocumentBaseConverter<*>>`
- `annotation` 作为 `serialization` 的公共 API 依赖暴露

### 文档

- 根 README 重写
- CONTRIBUTING 更新
- 每个模块增加 README
- ROADMAP 与变更记录

## 1.0.0

- 初始发布
- core / annotation / exception / schema / serialization / kotlin-module
- JSON / YAML / XML / Properties / TOML / CSV / Ion / CBOR / Smile / Avro / Protobuf
- Maven BOM
- GPG 签名发布

