package com.smartairport.matching.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Contact;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "Matching Service API",
                version = "1.0.0",
                description = "Batched ride-driver matching engine with H3 spatial indexing and Redlock concurrency.",
                contact = @Contact(name = "Smart Airport Team")
        )
)
public class OpenApiConfig {
}
