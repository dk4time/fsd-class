package com.fsd.approvalworkflow.support;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/**
 * Logs in through the real /api/auth/login endpoint (no shortcuts) and builds a MockMvc
 * that sends "Authorization: Bearer <token>" with every request.
 * All sample users have the password Password@123.
 */
public final class TestAuth {

    public static final String PASSWORD = "Password@123";

    private TestAuth() {
    }

    public static MockMvc anonymous(WebApplicationContext ctx) {
        return MockMvcBuilders.webAppContextSetup(ctx).apply(springSecurity()).build();
    }

    public static String login(MockMvc mvc, String email) throws Exception {
        String body = "{\"email\": \"" + email + "\", \"password\": \"" + PASSWORD + "\"}";
        String json = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.data.accessToken");
    }

    public static MockMvc as(WebApplicationContext ctx, String email) throws Exception {
        String token = login(anonymous(ctx), email);
        return MockMvcBuilders.webAppContextSetup(ctx)
                .apply(springSecurity())
                .defaultRequest(get("/").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .build();
    }
}
