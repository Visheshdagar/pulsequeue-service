package com.visheshdagar.pulsequeue.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI pulseQueueOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("PulseQueue Service API")
                        .version("1.0.0")
                        .description("Idempotent job queue with token-bucket rate limiting, exponential backoff retries, and dead-letter queue replay.")
                        .contact(new Contact().name("Vishesh Dagar").email("vishudagar995@gmail.com").url("https://visheshdagar.github.io")));
    }
}
