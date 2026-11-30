package com.mingliqiye.document.spring.boot4.autoconfigure

import com.mingliqiye.document.format.yaml.YamlMapper
import com.mingliqiye.document.spring.boot4.autoconfigure.DocumentHttpMessageConverter
import org.springframework.http.MediaType
import org.springframework.http.converter.HttpMessageConverters
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

/**
 * YAML 转换器注册器。
 *
 * 把基于 [YamlMapper] 的 [DocumentHttpMessageConverter] 加入 Spring MVC。
 */
public open class YamlWebMvcConfigurer(private val yamlMapper: YamlMapper) : WebMvcConfigurer {

    override fun configureMessageConverters(builder: HttpMessageConverters.ServerBuilder) {
        builder.addCustomConverter(
            DocumentHttpMessageConverter(
                yamlMapper,
                MediaType.parseMediaType("application/yaml"),
                MediaType.parseMediaType("text/yaml"),
                MediaType.parseMediaType("application/x-yaml"),
                MediaType.parseMediaType("text/x-yaml"),
            ),
        )
    }
}
