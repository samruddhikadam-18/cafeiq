package com.cafeiq.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {
    @Bean
    public OpenAPI cafeIqOpenAPI() {
        return new OpenAPI().info(new Info()
                .title("CafeIQ API")
                .version("1.0.0")
                .description("AI-Powered Autonomous Cafe Management Platform — Core Backend Services"));
    }
}
