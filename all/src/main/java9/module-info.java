/**
 * `mingli-document-all` 聚合模块的 JPMS 描述。
 *
 * 该模块本身不含实现，只通过 Maven/Gradle 依赖聚合全部可发布模块。
 * 依赖中含 `record-support`（JDK 17+）与 `jpa-hibernate`，因此完整 classpath
 * 的运行期要求按这两个模块的约束处理。
 */
module com.mingliqiye.document.all {
    requires transitive com.mingliqiye.document.contract;

    exports com.mingliqiye.document.all;

    requires transitive com.mingliqiye.document.annotation;
    requires transitive com.mingliqiye.document.exception;
    requires transitive com.mingliqiye.document.core;
    requires transitive com.mingliqiye.document.schema;
    requires transitive com.mingliqiye.document.schema.registry;
    requires transitive com.mingliqiye.document.validation;
    requires transitive com.mingliqiye.document.jdbc;
    requires transitive com.mingliqiye.document.jpa;
    requires transitive com.mingliqiye.document.jpa.hibernate;
    requires transitive com.mingliqiye.document.serialization;
    requires transitive com.mingliqiye.document.kotlin.module;
    requires transitive com.mingliqiye.document.record.support;
    requires transitive com.mingliqiye.document.codegen;
    requires transitive com.mingliqiye.document.openapi;

    requires transitive com.mingliqiye.document.format.json;
    requires transitive com.mingliqiye.document.format.yaml;
    requires transitive com.mingliqiye.document.format.xml;
    requires transitive com.mingliqiye.document.format.properties;
    requires transitive com.mingliqiye.document.format.toml;
    requires transitive com.mingliqiye.document.format.csv;
    requires transitive com.mingliqiye.document.format.ion;
    requires transitive com.mingliqiye.document.format.cbor;
    requires transitive com.mingliqiye.document.format.smile;
    requires transitive com.mingliqiye.document.format.avro;
    requires transitive com.mingliqiye.document.format.protobuf;
}
