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
                        .version("stage-04")
                        .description("""
                                Stage 4: the Stage 3 user API, now stored in **MongoDB**, with paging, search, filters, sorting and statistics.

                                * Every response uses the common envelope: `success, status, code, message, data, errors, timestamp, path`.
                                * Data is stored in MongoDB (`MONGODB_URI`). The 7 sample users are loaded on first start.
                                """))
                .addTagsItem(new Tag().name("Users").description("Create, search, read, update and delete users"));
    }
}
