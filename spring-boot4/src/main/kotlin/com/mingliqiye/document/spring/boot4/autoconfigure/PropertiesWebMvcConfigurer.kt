package com.mingliqiye.document.spring.boot4.autoconfigure

import com.mingliqiye.document.format.properties.PropertiesMapper
import com.mingliqiye.document.spring.boot4.autoconfigure.DocumentHttpMessageConverter
import org.springframework.http.MediaType
import org.springframework.http.converter.HttpMessageConverters
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

/**
 * Java Properties 转换器注册器。
 *
 * 把基于 [PropertiesMapper] 的 [DocumentHttpMessageConverter] 加入 Spring MVC。
 */
public open class PropertiesWebMvcConfigurer(private val propertiesMapper: PropertiesMapper) : WebMvcConfigurer {

    override fun configureMessageConverters(builder: HttpMessageConverters.ServerBuilder) {
        builder.addCustomConverter(
            DocumentHttpMessageConverter(
                propertiesMapper,
                MediaType.parseMediaType("application/x-java-properties"),
                MediaType.parseMediaType("text/x-java-properties"),
            ),
        )
    }
}
