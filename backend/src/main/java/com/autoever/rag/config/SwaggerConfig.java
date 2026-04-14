package com.autoever.rag.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SwaggerConfig {

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("RAG Document Q&A Service API")
                        .description("PDF 문서 기반 RAG 질의응답 서비스 API")
                        .version("1.0.0")
                        .contact(new Contact()
                                .name("Hyundai AutoEver")
                                .email("developer@autoever.com")));
    }
}
