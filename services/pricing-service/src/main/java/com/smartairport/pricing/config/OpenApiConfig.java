package com.smartairport.pricing.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Contact;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "Pricing Service API",
                version = "1.0.0",
                description = "Dynamic pricing engine with Strategy Pattern — Standard, Surge, and Airport Pool strategies.",
                contact = @Contact(name = "Smart Airport Team")
        )
)
public class OpenApiConfig {
}
