package com.ledger.ledger_backend.common

import io.swagger.v3.oas.models.OpenAPI
import io.swagger.v3.oas.models.info.Info
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class OpenApiConfig {

    @Bean
    fun openApi(): OpenAPI = OpenAPI().info(
        Info()
            .title("Ledger API")
            .version("0.1.0")
            .description("Accounts, idempotent transfers, and a double-entry ledger")
    )
}