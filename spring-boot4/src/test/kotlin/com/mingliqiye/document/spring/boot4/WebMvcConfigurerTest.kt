package com.mingliqiye.document.spring.boot4

import com.mingliqiye.document.format.csv.CsvMapper
import com.mingliqiye.document.format.json.JsonMapper
import com.mingliqiye.document.format.properties.PropertiesMapper
import com.mingliqiye.document.format.toml.TomlMapper
import com.mingliqiye.document.format.xml.XmlMapper
import com.mingliqiye.document.format.yaml.YamlMapper
import com.mingliqiye.document.spring.boot4.autoconfigure.CsvWebMvcConfigurer
import com.mingliqiye.document.spring.boot4.autoconfigure.DocumentHttpMessageConverter
import com.mingliqiye.document.spring.boot4.autoconfigure.JsonWebMvcConfigurer
import com.mingliqiye.document.spring.boot4.autoconfigure.PropertiesWebMvcConfigurer
import com.mingliqiye.document.spring.boot4.autoconfigure.TomlWebMvcConfigurer
import com.mingliqiye.document.spring.boot4.autoconfigure.XmlWebMvcConfigurer
import com.mingliqiye.document.spring.boot4.autoconfigure.YamlWebMvcConfigurer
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

    @Test
    fun yamlConfigurerRegistersConverter() {
        val builder = HttpMessageConverters.forServer()
        YamlWebMvcConfigurer(YamlMapper()).configureMessageConverters(builder)
        assertTrue(builder.build().any { it is DocumentHttpMessageConverter })
    }

    @Test
    fun tomlConfigurerRegistersConverter() {
        val builder = HttpMessageConverters.forServer()
        TomlWebMvcConfigurer(TomlMapper()).configureMessageConverters(builder)
        assertTrue(builder.build().any { it is DocumentHttpMessageConverter })
    }

    @Test
    fun csvConfigurerRegistersConverter() {
        val builder = HttpMessageConverters.forServer()
        CsvWebMvcConfigurer(CsvMapper()).configureMessageConverters(builder)
        assertTrue(builder.build().any { it is DocumentHttpMessageConverter })
    }

    @Test
    fun propertiesConfigurerRegistersConverter() {
        val builder = HttpMessageConverters.forServer()
        PropertiesWebMvcConfigurer(PropertiesMapper()).configureMessageConverters(builder)
        assertTrue(builder.build().any { it is DocumentHttpMessageConverter })
    }
}
