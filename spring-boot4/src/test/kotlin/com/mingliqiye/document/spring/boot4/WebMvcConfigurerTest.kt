package com.mingliqiye.document.spring.boot4

import com.mingliqiye.document.format.json.JsonMapper
import com.mingliqiye.document.format.xml.XmlMapper
import com.mingliqiye.document.spring.boot4.autoconfigure.json.JsonWebMvcConfigurer
import com.mingliqiye.document.spring.boot4.autoconfigure.xml.XmlWebMvcConfigurer
import com.mingliqiye.document.spring.boot4.converter.DocumentHttpMessageConverter
import org.springframework.http.converter.HttpMessageConverters
import kotlin.test.Test
import kotlin.test.assertTrue

class WebMvcConfigurerTest {

    @Test
    fun jsonConfigurerRegistersConverter() {
        val builder = HttpMessageConverters.forServer()
        JsonWebMvcConfigurer(JsonMapper()).configureMessageConverters(builder)
        assertTrue(builder.build().any { it is DocumentHttpMessageConverter })
    }

    @Test
    fun xmlConfigurerRegistersConverter() {
        val builder = HttpMessageConverters.forServer()
        XmlWebMvcConfigurer(XmlMapper()).configureMessageConverters(builder)
        assertTrue(builder.build().any { it is DocumentHttpMessageConverter })
    }
}
