package com.mingliqiye.document.spring.boot4.autoconfigure.json

import com.mingliqiye.document.format.json.JsonMapper
import com.mingliqiye.document.spring.boot4.converter.DocumentHttpMessageConverter
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass
import org.springframework.http.MediaType
import org.springframework.http.converter.HttpMessageConverters
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

@ConditionalOnClass(name = ["com.mingliqiye.document.format.json.JsonMapper"])
/**
 * JSON 转换器注册器。
 *
 * 把基于 [JsonMapper] 的 [DocumentHttpMessageConverter] 加入 Spring MVC 的
 * 服务端转换器列表。
 */
public open class JsonWebMvcConfigurer(private val jsonMapper: JsonMapper) : WebMvcConfigurer {
    override fun configureMessageConverters(builder: HttpMessageConverters.ServerBuilder) {
        builder.addCustomConverter(
            DocumentHttpMessageConverter(
                jsonMapper,
                MediaType.APPLICATION_JSON,
                MediaType.parseMediaType("application/*+json"),
            ),
        )
    }
}
