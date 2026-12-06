package com.outbox.configuration;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Lazy;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

@AutoConfiguration
public class ObjectMapperAutoConfiguration {

    @ConditionalOnMissingBean
    @ConditionalOnProperty(value = "outbox.create-object-mapper-if-missed", havingValue = "true")
    @Lazy
    @Bean
    public ObjectMapper objectMapper() {
        return JsonMapper.builder()
            .build();
    }

}
