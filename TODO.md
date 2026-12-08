# TODO

当前分支：`dev`，版本 `2.8.2`。

## 已完成（2.4.0）

- jpa-hibernate
- JPA @Convert / Map 关联 / 多态
- Hibernate Map 关联 / 多态
- Avro logical type
- XML / Properties / TOML / CSV maxDepth
- TOML 注释便捷 API
- 21 个显式 MR-JAR module-info
- DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES
- @DocumentNaming / @DocumentInclude
- 对象映射便捷 API
- reified 扩展迁移到 kotlin-module

## 已完成（2.8.2）

- 修复 JDK 17+ 强封装下 JDK 类型字段序列化崩溃（`InaccessibleObjectException`）
- 流式 / Node 树写出路径 JDK 标量短路，`Path` 因实现 `Iterable` 单独特判
- Bean 元数据反射改为可失败探测，不可访问成员安全降级
- `DocumentHttpMessageConverter` 不再接管 `Resource` / `InputStream` / `File` / `Path` /
  `URI` / `URL`
- 修复 JDK 25 下 `format-xml` 的 JAXP 默认元素深度限制问题
- 全量构建 1950 tests 通过（JDK 8 / 17 / 21 / 25）

## 已完成（2.8.1）

- `spring-boot4` 手写配置元数据与配置处理器合并
- 文档与版本更新

## 已完成（2.8.0）

- `@DocumentBeanCodec` KSP 纯代码生成（纯 Node serializer/deserializer）
- `spring-boot4` 模块：Spring Boot 4 文本格式自动配置
- `document.config.*` 与格式专属配置
- 每格式 `document.config.<format>.autoconfigure` 独立开关
- 格式 ConfigBuilder `baseConfig(DocumentMapperConfig)`
- 全量构建 1943 tests 通过

## 已完成（2.7.1）

- Jackson 2.23.0 依赖升级
- core-concepts 表格修复

## 已完成（2.7.0）

- 新增 contract 模块，annotation 只保留注解
- DocumentMapperApi 六接口拆分、DocumentMapper 实现拆分
- serialization-kotlin 改名为 kotlin-module
- DocumentEnum / 1918 tests 通过

## 已完成（2.6.0）

- 11 个格式配置项与行为补全、公开配置矩阵、1909 tests 通过
- 新增 `mingli-document-all` / `mingli-document-jdk8-all` 聚合模块

## 已完成（2.5.1）

- YAML / JSON `NUMBER` / `BOOLEAN` 标量映射到 `String` 属性的文本转换修复
- 增加 YAML 与 kotlin-module 回归测试

## 已完成（2.5.0）

- Java record 支持独立为 `record-support` 模块（JDK 17+）：`JavaRecordSupport` SPI +
  `ServiceLoader`，JDK 8-15 / 无 provider 时安全降级
- record 映射测试迁移：删除 `:serialization:recordTest`，改在 `:record-support:test`
  （JDK 17 工具链）执行
- BOM 纳入 `record-support`；GraalVM 初始化参数改指 `JavaRecordSupportLoader`
- 26 个显式 MR-JAR module-info：补齐 `kotlin-module` / `record-support` / `codegen` /
  `codegen-test` / `openapi`；`record-support` 提供 `provides JavaRecordSupport`，
  `codegen` 提供 KSP `provides SymbolProcessorProvider`
- `format-json` jlink 镜像（`:format-json:jlinkImage`），alias-for 1.0.5 / mingli-exception 1.1.2-Final 显式模块
- JPA 剩余映射细节：`@Convert(attributeName)` 嵌套路径、关系属性 `@Convert`、
  `@MapKeyJoinColumn` 实体 Map 键（含复合主键标识符文本）、jpa-hibernate
  `fromNode` 关联引用解析支持 `@EmbeddedId`/`@IdClass` 复合主键
- native-image CI：`.github/workflows/native-image.yml`（GraalVM JDK21 / Linux）

## 已放弃

- Gitea CI
- Maven Central 发布
- classpath 扫描（autoApply 转换器 / 多态子类自动发现）：保持显式注册，原因见
  `jpa/README.md` 的“为什么不做 classpath 扫描”

## 保留待办

- 暂无阻塞项；第三方自动模块导致的 jlink 范围限制见 `docs/guide/jpms.md`
