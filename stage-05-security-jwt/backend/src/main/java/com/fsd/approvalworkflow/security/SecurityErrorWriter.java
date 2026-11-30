package com.fsd.approvalworkflow.security;

import java.io.IOException;

import com.fsd.approvalworkflow.common.exception.ErrorCode;
import com.fsd.approvalworkflow.common.response.ApiResponse;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

import tools.jackson.databind.json.JsonMapper;

/**
 * Writes the common error envelope directly to the response.
 *
 * Needed because security errors happen in the filter chain, BEFORE a controller is
 * chosen, so @RestControllerAdvice never sees them. Without this, a missing token would
 * produce Spring's default empty 401 and break the "one shape for every response" rule.
 */
@Component
public class SecurityErrorWriter {

    private final JsonMapper json;

    public SecurityErrorWriter(JsonMapper json) {
        this.json = json;
    }

    public void write(HttpServletRequest request, HttpServletResponse response, ErrorCode code, String message) throws IOException {
        response.setStatus(code.status().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        json.writeValue(response.getOutputStream(), ApiResponse.error(code, message, null, request.getRequestURI()));
    }
}
