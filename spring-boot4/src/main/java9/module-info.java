/**
 * {@code mingli-document} Spring Boot 4 适配模块的 JPMS 模块描述。
 */
module com.mingliqiye.document.spring.boot4 {
    requires transitive kotlin.stdlib;
    requires transitive com.mingliqiye.document.serialization;
    requires static com.mingliqiye.document.format.json;
    requires static com.mingliqiye.document.format.xml;
    requires static com.mingliqiye.document.format.yaml;
    requires static com.mingliqiye.document.format.toml;
    requires static com.mingliqiye.document.format.csv;
    requires static com.mingliqiye.document.format.properties;
    requires static com.mingliqiye.document.kotlin.module;

    requires spring.beans;
    requires spring.boot;
    requires spring.context;
    requires spring.web;
    requires spring.webmvc;
    requires spring.boot.autoconfigure;

    exports com.mingliqiye.document.spring.boot4.autoconfigure;
}
