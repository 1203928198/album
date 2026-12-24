package com.example.ht.config;

import io.swagger.v3.oas.models.ExternalDocumentation;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {
    @Bean
    public OpenAPI htOpenAPI() {
        return new OpenAPI()
                .info(new Info().title("HT Backend API")
                        .description("HT 平台后端接口文档")
                        .version("v1"))
                .externalDocs(new ExternalDocumentation().description("项目文档").url("/docs"));
    }
}

