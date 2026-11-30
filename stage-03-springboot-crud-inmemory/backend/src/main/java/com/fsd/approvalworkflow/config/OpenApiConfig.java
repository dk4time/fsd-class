package com.fsd.approvalworkflow.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.tags.Tag;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Title and description shown at the top of Swagger UI (http://localhost:8080/swagger-ui.html).
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI approvalWorkflowOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Enterprise Approval Workflow API")
                        .version("stage-03")
                        .description("""
                                Stage 3: user CRUD with **in-memory** storage.

                                * Every response uses the common envelope: `success, status, code, message, data, errors, timestamp, path`.
                                * Seven sample users (ADMIN, REVIEWER, USER) are loaded at startup.
                                * Data is lost on restart. Stage 4 replaces the in-memory map with MongoDB.
                                """))
                .addTagsItem(new Tag().name("Users").description("Create, read, update and delete users"));
    }
}
