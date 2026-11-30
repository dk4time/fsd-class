package com.fsd.approvalworkflow.security;

import java.io.IOException;

import com.fsd.approvalworkflow.common.exception.ErrorCode;
import com.fsd.approvalworkflow.security.jwt.JwtAuthenticationFilter;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

/** 401: no valid login. Called by Spring Security when an anonymous request hits a protected URL. */
@Component
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final SecurityErrorWriter writer;

    public RestAuthenticationEntryPoint(SecurityErrorWriter writer) {
        this.writer = writer;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException ex) throws IOException {
        Object reason = request.getAttribute(JwtAuthenticationFilter.AUTH_ERROR);
        writer.write(request, response, ErrorCode.UNAUTHORIZED,
                reason != null ? reason.toString() : "Please log in to use this API.");
    }
}
