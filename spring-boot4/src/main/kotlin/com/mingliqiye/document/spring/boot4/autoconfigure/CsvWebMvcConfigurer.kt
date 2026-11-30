package com.mingliqiye.document.spring.boot4.autoconfigure

import com.mingliqiye.document.format.csv.CsvMapper
import com.mingliqiye.document.spring.boot4.autoconfigure.DocumentHttpMessageConverter
import org.springframework.http.MediaType
import org.springframework.http.converter.HttpMessageConverters
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

/**
 * CSV 转换器注册器。
 *
 * 把基于 [CsvMapper] 的 [DocumentHttpMessageConverter] 加入 Spring MVC。
 */
public open class CsvWebMvcConfigurer(private val csvMapper: CsvMapper) : WebMvcConfigurer {

    override fun configureMessageConverters(builder: HttpMessageConverters.ServerBuilder) {
        builder.addCustomConverter(
            DocumentHttpMessageConverter(
                csvMapper,
                MediaType.parseMediaType("text/csv"),
                MediaType.parseMediaType("application/csv"),
            ),
        )
    }
}
