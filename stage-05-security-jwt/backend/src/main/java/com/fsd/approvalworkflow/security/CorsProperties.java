package com.fsd.approvalworkflow.security;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** app.cors.allowed-origins: the frontend URLs allowed to call this API from a browser (Stage 9 dev server, Stage 12 live site). */
@ConfigurationProperties(prefix = "app.cors")
public record CorsProperties(List<String> allowedOrigins) {
}
