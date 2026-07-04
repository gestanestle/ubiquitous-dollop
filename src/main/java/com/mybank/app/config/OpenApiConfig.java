package com.mybank.app.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "MyBank API",
                version = "v1",
                description = "REST API for managing customers, accounts, and account transactions."
        ),
        tags = {
                @Tag(
                        name = "Customer Management",
                        description = "Operations for creating customers and retrieving customer profiles with their accounts."
                ),
                @Tag(
                        name = "Account Operations",
                        description = "Operations for opening accounts, posting transactions, and retrieving transaction history and summaries."
                )
        }
)
public class OpenApiConfig {
}
