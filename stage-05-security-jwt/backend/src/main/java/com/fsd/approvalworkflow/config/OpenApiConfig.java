package com.fsd.approvalworkflow.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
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
                        .version("stage-05")
                        .description("""
                                Stage 5: JWT security on top of the Stage 4 user API.

                                **How to log in here**
                                1. `POST /api/auth/login` with `asha@approvalflow.test` / `Password@123` (or any sample user).
                                2. The response sets an HttpOnly cookie, so the next calls from this page are already logged in.
                                3. Or copy `data.accessToken`, click **Authorize**, and paste it.

                                Users: admin@approvalflow.test (ADMIN), ravi.reviewer@ / meena.reviewer@ (REVIEWER), asha@ / karthik@ / divya@ (USER), suresh@ (inactive).
                                Log in as the ADMIN to manage users; as anyone else you can only read your own account.
                                """))
                .components(new Components().addSecuritySchemes("bearerAuth", new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"))
                .addTagsItem(new Tag().name("Auth").description("Register, log in, log out, current user"))
                .addTagsItem(new Tag().name("Users").description("User management (ADMIN); read your own account (everyone)"));
    }
}
