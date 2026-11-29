/**
 * `mingli-document-jdk8-all` 的 JPMS 描述。
 *
 * 仅聚合可在 JDK 8 运行期使用的模块；不包含 `jpa` / `jpa-hibernate` /
 * `validation` / `record-support` 这些依赖 Java 11+/17+ 的模块。
 */
module com.mingliqiye.document.jdk8.all {
    requires transitive com.mingliqiye.document.contract;

    exports com.mingliqiye.document.jdk8.all;

    requires transitive com.mingliqiye.document.annotation;
    requires transitive com.mingliqiye.document.exception;
    requires transitive com.mingliqiye.document.core;
    requires transitive com.mingliqiye.document.schema;
    requires transitive com.mingliqiye.document.schema.registry;
    requires transitive com.mingliqiye.document.jdbc;
    requires transitive com.mingliqiye.document.serialization;
    requires transitive com.mingliqiye.document.kotlin.module;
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
