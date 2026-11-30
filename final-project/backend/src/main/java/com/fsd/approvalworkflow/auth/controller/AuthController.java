package com.fsd.approvalworkflow.auth.controller;

import com.fsd.approvalworkflow.auth.dto.LoginRequest;
import com.fsd.approvalworkflow.auth.dto.LoginResponse;
import com.fsd.approvalworkflow.auth.dto.RegisterRequest;
import com.fsd.approvalworkflow.auth.service.AuthService;
import com.fsd.approvalworkflow.common.response.ApiResponse;
import com.fsd.approvalworkflow.security.jwt.AuthCookies;
import com.fsd.approvalworkflow.security.jwt.JwtService;
import com.fsd.approvalworkflow.security.jwt.VerifiedToken;
import com.fsd.approvalworkflow.user.dto.UserResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Auth")
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService service;
    private final AuthCookies cookies;
    private final JwtService jwtService;

    public AuthController(AuthService service, AuthCookies cookies, JwtService jwtService) {
        this.service = service;
        this.cookies = cookies;
        this.jwtService = jwtService;
    }

    @Operation(summary = "Register (public)", description = "Creates an active USER account. Returns 201. 409 EMAIL_EXISTS if the email is taken.")
    @SecurityRequirements // public: no lock icon in Swagger
    @PostMapping("/register")
    public ResponseEntity<ApiResponse<UserResponse>> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.created("Account created. You can log in now.", service.register(request)));
    }

    @Operation(summary = "Log in (public)",
            description = "Returns the token in the body AND sets it as an HttpOnly cookie. "
                    + "In Swagger, the cookie alone is enough for the next calls; or copy accessToken into Authorize.")
    @SecurityRequirements
    @PostMapping("/login")
    public ResponseEntity<ApiResponse<LoginResponse>> login(@Valid @RequestBody LoginRequest request) {
        AuthService.LoginResult result = service.login(request);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookies.withToken(result.token().token(), jwtService.expiration()).toString())
                .body(ApiResponse.ok("Welcome, " + result.body().user().name(), result.body()));
    }

    @Operation(summary = "Log out", description = "Blocks this token until it expires and clears the cookie.")
    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(Authentication authentication) {
        service.logout((VerifiedToken) authentication.getDetails());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookies.cleared().toString())
                .body(ApiResponse.ok("Logged out", null));
    }

    @Operation(summary = "The logged-in user")
    @GetMapping("/me")
    public ApiResponse<UserResponse> me() {
        return ApiResponse.ok("Current user", service.me());
    }
}
