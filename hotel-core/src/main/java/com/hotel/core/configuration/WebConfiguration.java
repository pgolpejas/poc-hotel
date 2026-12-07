package com.hotel.core.configuration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

@Configuration
public class WebConfiguration implements WebMvcConfigurer {

    /**
     * Jackson 3 serialises temporal values as ISO-8601 strings by default.
     * Pretty printing is the only customisation kept.
     */
    @Bean
    public JsonMapper.Builder jacksonBuilder() {
        return JsonMapper.builder()
            .enable(SerializationFeature.INDENT_OUTPUT);
    }

}
