package com.fsd.approvalworkflow.security;

import java.io.IOException;

import com.fsd.approvalworkflow.common.exception.ErrorCode;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

/** 403: logged in, but the URL rules in SecurityConfig do not allow this role (e.g. USER on /api/users/stats). */
@Component
public class RestAccessDeniedHandler implements AccessDeniedHandler {

    private final SecurityErrorWriter writer;

    public RestAccessDeniedHandler(SecurityErrorWriter writer) {
        this.writer = writer;
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException ex) throws IOException {
        writer.write(request, response, ErrorCode.FORBIDDEN_ACTION, "Your role is not allowed to access this resource.");
    }
}
