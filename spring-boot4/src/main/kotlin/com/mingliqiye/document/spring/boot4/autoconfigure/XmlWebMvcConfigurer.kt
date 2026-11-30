package com.mingliqiye.document.spring.boot4.autoconfigure

import com.mingliqiye.document.format.xml.XmlMapper
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass
import org.springframework.http.MediaType
import org.springframework.http.converter.HttpMessageConverters
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

@ConditionalOnClass(name = ["com.mingliqiye.document.format.xml.XmlMapper"])
/**
 * XML 转换器注册器。
 *
 * 把基于 [com.mingliqiye.document.format.xml.XmlMapper] 的 [DocumentHttpMessageConverter] 加入 Spring MVC 的
 * 服务端转换器列表。
 */
public open class XmlWebMvcConfigurer(private val xmlMapper: XmlMapper) : WebMvcConfigurer {
    override fun configureMessageConverters(builder: HttpMessageConverters.ServerBuilder) {
        builder.addCustomConverter(
            DocumentHttpMessageConverter(
                xmlMapper,
                MediaType.APPLICATION_XML,
                MediaType.TEXT_XML,
                MediaType.parseMediaType("application/*+xml"),
            ),
        )
    }
}
