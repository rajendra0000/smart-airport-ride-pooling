package com.smartairport.trip.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Contact;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "Trip Service API",
                version = "1.0.0",
                description = "Ride lifecycle management — create, track, cancel, and complete rides.",
                contact = @Contact(name = "Smart Airport Team")
        )
)
public class OpenApiConfig {
}
