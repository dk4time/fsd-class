package com.fsd.approvalworkflow.security;

import java.util.List;

import com.fsd.approvalworkflow.security.jwt.AuthCookies;
import com.fsd.approvalworkflow.security.jwt.JwtAuthenticationFilter;
import com.fsd.approvalworkflow.security.jwt.JwtService;
import com.fsd.approvalworkflow.security.jwt.RevokedTokenRepository;
import com.fsd.approvalworkflow.user.repository.UserRepository;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * The security rules in one place.
 *
 * Three layers protect every action:
 *   1. URL rules (below)              coarse: public / logged in / ADMIN-only URLs
 *   2. @PreAuthorize on controllers   per endpoint: "only ADMIN may create users"
 *   3. checks in the services         per record: "is this your own account?" (UserService)
 */
@Configuration
@EnableMethodSecurity // turns on @PreAuthorize
public class SecurityConfig {

    @Bean
    public SecurityFilterChain apiSecurity(HttpSecurity http,
                                           JwtService jwtService,
                                           RevokedTokenRepository revokedTokens,
                                           UserRepository users,
                                           AuthCookies cookies,
                                           SecurityErrorWriter errorWriter,
                                           RestAuthenticationEntryPoint entryPoint,
                                           RestAccessDeniedHandler accessDeniedHandler) throws Exception {
        http
                // No server session: every request carries its own token (STATELESS).
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // CSRF tokens protect session cookies. Our cookie is SameSite=Lax, which already stops
                // cross-site POST/PUT/DELETE from sending it, and Bearer headers are never sent automatically.
                .csrf(csrf -> csrf.disable())
                .cors(Customizer.withDefaults())          // uses the corsConfigurationSource bean below
                .formLogin(f -> f.disable())              // no HTML login page
                .httpBasic(b -> b.disable())              // no browser password pop-up
                .logout(l -> l.disable())                 // we have our own /api/auth/logout

                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST, "/api/auth/register", "/api/auth/login").permitAll()
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        .requestMatchers("/error").permitAll()
                        .requestMatchers("/api/users/stats").hasRole("ADMIN")   // a URL rule (UserController repeats it)
                        .anyRequest().authenticated())    // everything else: any logged-in user

                .exceptionHandling(e -> e
                        .authenticationEntryPoint(entryPoint)          // 401 in our envelope
                        .accessDeniedHandler(accessDeniedHandler))     // 403 in our envelope

                .addFilterBefore(new JwtAuthenticationFilter(jwtService, revokedTokens, users, cookies, errorWriter),
                        UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    /** BCrypt with cost 10 (2^10 rounds): about 50-100 ms per check, slow on purpose against guessing. */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(10);
    }

    /**
     * We authenticate with our own filter, not with Spring's username/password machinery.
     * Declaring this bean stops Spring Boot from creating a default user with a random
     * password (and printing that password in the log).
     */
    @Bean
    public UserDetailsService noDefaultUser() {
        return username -> {
            throw new UsernameNotFoundException("Login is handled by /api/auth/login");
        };
    }

    /** Which browser origins may call the API, and with cookies (allowCredentials). */
    @Bean
    public CorsConfigurationSource corsConfigurationSource(CorsProperties props) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(props.allowedOrigins() == null ? List.of() : props.allowedOrigins());
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        cors.setAllowCredentials(true); // the browser may send our cookie; origins must then be listed exactly, never "*"
        cors.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", cors);
        return source;
    }
}
