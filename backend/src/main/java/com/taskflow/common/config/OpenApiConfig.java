package com.taskflow.common.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Metadata shown at the top of Swagger UI.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI taskFlowOpenApi() {
        return new OpenAPI().info(new Info()
                .title("TaskFlow API")
                .description("REST API for the TaskFlow task management platform")
                .version("v1"));
    }
}
