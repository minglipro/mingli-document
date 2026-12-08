# ROADMAP

本文件记录 `mingli-document` 后续能力补齐路线。

按批次推进；每批完成后必须：

```text
实现 -> 模块测试 -> clean ktlintCheck build -> 文档 -> 原子提交
```

---

## 阶段 0：发布基线

- [x] dev -> master
- [x] 版本升级
- [x] 全量构建
- [x] Maven 私服发布
- [x] GitHub 推送

---

## 阶段 1：高级数据绑定

- [x] 字段命名策略（SNAKE_CASE / KEBAB_CASE / UPPER_CAMEL）
- [x] 多态类型（type 字段 + 类型注册）
- [x] 构造器注入
- [x] Builder 模式实例化
- [x] 输入本地 `$ref` 解析
- [x] 对象身份引用序列化
- [x] Java record（2.0.0 内嵌支持；2.5.0 起独立为 `record-support` 模块，JDK 17+）
- [x] Kotlin value class / sealed class
- [x] 只读属性
- [x] 字段 merge / update

---

## 阶段 2：格式协议完整性

- [x] Avro：非默认 codec、appendTo
- [x] Avro：完整 logical type
- [x] Protobuf：extensions、group、MessageSet、proto3 语义
- [x] XML：混合内容顺序保留
- [x] CBOR sequence
- [x] CBOR：canonical map key 排序
- [x] CBOR：可选 tag 保真
- [x] Ion：timestamp / symbol / clob / blob 类型保真
- [x] YAML：自定义 tag（跨文档 anchor 规范不支持）
- [x] TOML：注释保留（独立注释模型）
- [x] CSV：嵌套结构 / 多级 Schema
- [x] Smile：多消息流

---

## 阶段 3：性能与流式

- [x] CSV 原生 Token Reader
- [x] Properties 原生 Token Reader
- [x] TOML 原生 Token Reader
- [x] YAML 原生 Token Reader
- [x] XML 原生 Token Reader（默认配置）
- [x] JSON 紧凑模式纯字节写出
- [x] Schubfach Double 最短格式化
- [x] 运行期属性访问代码生成
- [x] 编译期枚举转换器源码生成
- [x] 运行期 Bean 编解码器生成
- [x] 编译期注解处理器 / KSP
- [x] 大文件流式 Bean 映射
- [x] 对象池 / 零拷贝

---

## 阶段 4：安全边界

- [x] Mapper 层 maxNodeDepth / maxNodeCount
- [x] CBOR / Smile 解析器 maxDepth
- [x] Protobuf 解析器 maxDepth
- [x] Avro 解析器 maxDepth
- [x] Ion 解析器 maxDepth
- [x] YAML 解析器 maxDepth
- [x] XML / Properties / TOML / CSV maxDepth
- [x] 全格式 maxInputSize
- [x] Node 树 maxStringLength
- [x] YAML alias 扩张限制
- [x] 持续 fuzz harness（fuzzContinuous）
- [x] Jazzer 覆盖率引导 fuzz
- [x] JQF 集成
- [x] 安全测试基线

---

## 阶段 5：Schema 与生态

- [x] JSON Schema（常用 draft-07 子集）
- [x] Schema Registry 适配
- [x] OpenAPI 3.0 生成
- [x] Bean Validation 集成
- [x] JDBC 数据库集成
- [x] JPA 实体注解映射（jpa 模块）
- [x] Hibernate Session / EntityManager 集成

---

## 阶段 6：构建与发布

- [x] 自定义 Charset
- [x] 原子文件写入
- [x] 自动创建父目录
- [x] CI/CD（GitHub Actions）
- [x] Maven Central 发布配置（已放弃，不计划发布）
- [x] SHA-256 校验和
- [x] CycloneDX JSON SBOM
- [x] JPMS 自动模块名（`Automatic-Module-Name`，所有可发布 jar）
- [x] JPMS `module-info`（Multi-Release jar：全部 29 个可发布模块；`record-support` 为 JDK 17 字节码并提供 `provides JavaRecordSupport`，`codegen` 通过 `provides` 声明 KSP 处理器，见 docs/guide/jpms.md）
- [x] GraalVM Native Image 实测通过（GraalVM JDK21 + VS BuildTools + Windows SDK）

> 已放弃：Gitea CI、Maven Central。

---

## 批次计划

| 批次 | 版本 | 内容 | 状态 |
|---|---|---|---|
| 第一批 | 1.x | Node/Bean 映射、11 种格式、Token、安全边界 | 完成 |
| 第二批 | 2.0.0 | 代码生成、类型系统、CBOR sequence、Smile 多消息、OpenAPI | 完成 |
| 第三批 | 2.1.0 | 流式 Bean、对象池、Schema Registry、Bean Validation | 完成 |
| 第四批 | 2.2.0 | JDBC、TOML 注释、JPMS 自动模块、GraalVM 配置 | 完成 |
| 第五批 | 2.3.0 | JPA、显式 MR-JAR、Native Image 实测 | 完成 |
| 第六批 | 2.4.0 | 对象映射 API、反序列化/命名/包含注解、JPMS 全量 | 完成 |
| 第七批 | 2.5.0 | record-support、jlink、Hibernate 细节、native-image CI | 完成 |
| 第八批 | 2.6.0 | 11 个格式配置完善、all / jdk8-all 聚合模块、XML 协议调整 | 完成 |
| 第九批 | 2.7.0 | contract 模块、Mapper API/实现拆分、kotlin-module 改名、DocumentEnum | 完成 |
| 第十批 | 2.7.1 | Jackson 2.23.0 依赖升级、文档修复 | 完成 |
| 第十一批 | 2.8.0 | Bean 纯代码生成、Spring Boot 4 适配、文本格式自动配置与格式专属配置 | 完成 |

---

## 1.1.0 交付状态

已验证：

- master / dev / v1.1.0 已推送 GitHub
- 私服 1.1.0 已发布
- `clean ktlintCheck build generateChecksums generateSbom` 成功
- 648 tests / 0 failures / 0 errors
- SHA-256 清单 53 个 jar
- SBOM 46 个组件

以下能力延后到 1.2.0：

- CBOR tag 保留
- Ion 类型保真

- 原生 Token Reader
- Ryu / Schubfach
- Jazzer / JQF 持续 fuzz
- 运行期 / 编译期代码生成
- 远程 `$ref`
- Maven Central 自动发布（已放弃）
---

## 1.2.0 交付状态

- master / dev / v1.2.0 已推送 GitHub
- 私服 1.2.0 已发布（annotation/exception 409 表示已存在且内容一致）
- 全量构建通过，657 tests / 0 failures
- 新增 Protobuf/Avro/Ion/YAML/XML 解析深度
- 新增可插拔远程 `$ref`
- 修复 GitHub Actions `gradlew` 执行权限

仍延后到 1.3.0：

- CBOR tag 保留
- Ion 类型保真
- 原生 Token Reader
- Ryu / Schubfach
- Jazzer / JQF 持续 fuzz
- 运行期 / 编译期代码生成
- Maven Central 自动发布（已放弃）
---

## 1.3.0 交付状态

- master / v1.3.0 已推送 GitHub；dev 保持了本地未推送
- 私服 1.3.0 全模块发布成功
- 全量构建与 691 tests 通过
- 新增 Ion 类型保真、CBOR tag 保真、CSV 原生 Token Reader、maxStringLength、YAML alias 限制

仍延后到 1.4.0：

- YAML / XML / Properties / TOML 原生 Token Reader
- Ryu / Schubfach
- Jazzer / JQF 持续 fuzz
- 运行期 / 编译期代码生成
---

## 1.4.0 交付状态

- master / v1.4.0 已推送 GitHub
- 私服 1.4.0 全模块发布成功
- 全量构建与 749 tests 通过
- 原生 Token Reader 覆盖 JSON/CBOR/Smile/Ion/CSV/Properties/TOML/YAML/XML
- JSON Double 使用 Schubfach
- 新增 fuzzContinuous 持续随机 fuzz
- dev 本地保持未推送

仍延后：

- Jazzer / JQF 覆盖率引导 fuzz
- 运行期 / 编译期代码生成
---

## 1.5.0 交付状态

- master / v1.5.0 已推送 GitHub
- 私服 1.5.0 全模块发布成功
- 全量构建与 749 tests 通过
- 新增 11 个 Jazzer 目标与 fuzzJazzer 任务
- fuzzContinuous 持续随机 fuzz
- dev 本地保持未推送

仍延后：

- JQF 集成
- 运行期 / 编译期代码生成
---

## 2.0.0 交付状态

- master / v2.0.0 已发布
- 私服 2.0.0 全模块发布成功
- 全量构建通过，1029 tests
- 新增 codegen / openapi 模块
- 运行期/编译期代码生成、JQF/Jazzer、原生 Token Reader、Schubfach、类型保真、record/只读/merge、CBOR sequence、Smile 多消息、Protobuf 高级语义、CSV 嵌套、YAML 自定义 tag、安全基线
- dev 本地保持未推送

仍延后：

- TOML 注释保留
- 大文件流式 Bean 映射
- 对象池 / 零拷贝
- Schema Registry 适配
- Bean Validation 集成
- 数据库 / ORM 集成
- JPMS module-info
- GraalVM Native Image
- Maven Central 实际发布（已放弃）
---

## 2.1.0 交付状态

- master / v2.1.0 发布
- 私服 2.1.0 全模块发布成功
- 全量构建通过，1191 tests
- 新增 schema-registry / validation 模块
- P1 全部完成：流式 Bean、缓冲池/零拷贝、Schema Registry、Bean Validation
- 文档站同步新增页面
---

## 2.2.0 交付状态

- master / v2.2.0 发布
- 私服 2.2.0 全模块发布
- P2 完成：JDBC、TOML 注释保留、JPMS Automatic-Module-Name、GraalVM 配置
- Maven Central 实际发布（已放弃）
- 显式 module-info / native-image 构建仍需后续 CI 验证

---

## dev 开发状态

- JPMS：全部 29 个可发布模块（含本批 `kotlin-module` / `record-support` / `codegen` /
  `codegen-test` / `openapi`）为 Multi-Release JAR，JDK 9+ 使用显式 `module-info`，不再有
  本库自动模块；JDK 8 字节码、classpath 用法与自动模块名保持不变。`record-support` 为
  JDK 17 字节码并通过 `provides JavaRecordSupport` 提供 record 支持；`codegen` 通过
  `provides SymbolProcessorProvider` 声明 KSP 处理器（依赖自动模块
  `symbol.processing.api`）。`format-json` 写 `Double` 使用 JDK `Double.toString`，
  module path 与 classpath 都不需要 `--add-exports`。

---

## 2.3.0 交付状态

- master / v2.3.0 发布
- 私服 2.3.0 全模块发布
- jpa 模块：JPA / Hibernate 实体注解映射
- 显式 module-info + Multi-Release JAR（5 个模块）
- GraalVM Native Image 实测通过（GraalVM JDK21 + Windows SDK）
- 全量构建 1342 tests 通过
- Maven Central 发布（已放弃）

---

## 2.4.0 交付状态

- master / v2.4.0 发布
- jpa-hibernate：Hibernate Session/EntityManager、懒加载、代理、Map 关联、多态
- jpa 高级映射：@Convert、autoApply、@Inheritance
- Avro 完整 logical type
- XML / Properties / TOML / CSV maxDepth
- TOML parseCommented / formatCommented
- 显式 MR-JAR module-info 扩展到 21 个模块
- 对象映射便捷 API：readTree / writeTree / readValue / writeValueAs* / readerFor / writer
- Kotlin reified 扩展迁移到 kotlin-module
- DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES
- @DocumentNaming / @DocumentInclude 类级与字段级注解
- DocumentModule 的 converter/serializer/deserializer 注册完善
- 全量构建 1566 tests 通过
- Gitea CI / Maven Central：已放弃
- 私服 / GitHub Release 已发布

## 2.8.2 交付状态

- 修复 JDK 17+ 强封装下 JDK 类型字段（`URI` / `Path` / `File` / `URL` / `Duration` /
  `Optional` 等）序列化抛出 `InaccessibleObjectException` 的问题
- 流式与 Node 树写出路径对 JDK 类型按标量输出，`Path` 因实现 `Iterable` 单独处理
- Bean 元数据反射改为可失败探测，不可访问的字段/访问器安全降级
- `DocumentHttpMessageConverter` 不再接管 `Resource` / `InputStream` / `File` / `Path` /
  `URI` / `URL` 响应类型
- 修复 JDK 25 下 `format-xml` 的 JAXP 默认元素深度限制问题
- 全量构建 1950 tests 通过（JDK 8 / 17 / 21 / 25）
- dev / v2.8.2 / 私服 / 文档站点发布

## 2.8.1 交付状态

- `spring-boot4` 增加 IDE 配置元数据
- 8 个配置分组、76 个配置项、9 组枚举提示
- 全量构建通过
- dev / v2.8.1 / 私服 / 文档站点发布

## 2.8.0 交付状态

- 新增 `@DocumentBeanCodec` KSP 纯代码生成
- 新增 `spring-boot4` 模块（JDK 17）
- JSON / XML / YAML / TOML / CSV / Properties 自动配置
- `document.config.*` 与 `document.config.<format>.*` 配置
- 每格式独立 `autoconfigure` 开关
- 格式 ConfigBuilder `baseConfig(DocumentMapperConfig)`
- 全量构建 1943 tests 通过
- dev / v2.8.0 / 私服 / 文档站点发布

## 2.7.1 交付状态

- CBOR / Smile / benchmarks 的 Jackson 依赖统一到 2.23.0
- 文档表格修复
- 全量构建 1918 tests 通过
- master / v2.7.1 / 私服 / GitHub Release / 文档站点发布

## 2.7.0 交付状态

- 新增 `contract` 模块，`annotation` 只保留注解
- `DocumentMapperApi` 拆分为六个方向/形态接口，`DocumentMapper` 实现拆分
- `serialization-kotlin` 改名为 `kotlin-module`（包名不变）
- 新增 `DocumentEnum<T>` 枚举值接口
- JPMS 显式模块增至 29 个
- 全量构建 1918 tests 通过
- master / v2.7.0 / 私服 / GitHub Release / 文档站点发布

## 2.6.0 交付状态

- 11 个格式模块（JSON/YAML/XML/CSV/TOML/Properties/Ion/CBOR/Smile/Avro/Protobuf）
  的 Read/Write Feature、Config/Builder、公共配置便捷方法与行为补全
- 新增 `mingli-document-all`（25 个模块，JDK 17+）聚合模块
- 新增 `mingli-document-jdk8-all`（21 个 JDK 8 模块）聚合模块
- BOM 收录两个聚合模块
- XML 默认不输出 `type`，新增 null/xsi:nil/空元素配置
- JPMS 显式模块增至 28 个
- 注释与 Markdown 文档清理
- 全量构建 1909 tests 通过
- master / v2.6.0 / 私服 / GitHub Release / 文档站点发布

## 2.5.1 交付状态

- 修复 YAML / JSON `NUMBER` / `BOOLEAN` 标量映射到 `String` 属性时的类型错误
- 新增 YAML 与 kotlin-module 回归测试
- 全量构建 1632 tests 通过
- master / v2.5.1 发布

## 2.5.0 交付状态

- Java record 支持独立为 `record-support` 模块（JDK 17+ 字节码）：`serialization` 改为
  公共 `JavaRecordSupport` SPI + `ServiceLoader` 加载，JDK 8-15 或无 provider 时安全降级；
  `module-info` 增加 `uses`
- 删除 `:serialization:recordTest`；record 映射测试迁移到 `:record-support:test`
  （JDK 17 工具链），serialization 测试保持 JDK 8 工具链
- BOM 纳入 `record-support`；GraalVM 运行期初始化参数改指 `JavaRecordSupportLoader`
- master / v2.5.0 发布
- 已验证：`:serialization:ktlintFormat :serialization:test :record-support:ktlintFormat
  :record-support:test` 通过；全量构建 1588 tests 通过
- JPA 剩余映射细节：`@Convert(attributeName)` 嵌套路径、关系属性 `@Convert`、
  `@MapKeyJoinColumn` 实体 Map 键（含 `@EmbeddedId`/`@IdClass` 复合主键文本）、
  jpa-hibernate 复合主键关联引用解析；classpath 扫描评估为不实现（保持显式注册）
- native-image CI：`.github/workflows/native-image.yml`（GraalVM JDK 21 / Linux runner）
- `format-json` 增加 `:format-json:jlinkImage`；`alias-for` 1.0.5 与
  `mingli-exception` 1.1.2-Final 提供显式模块，JSON 依赖链可 jlink
- 全量构建 1630 tests 通过