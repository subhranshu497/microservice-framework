package com.platform.framework.security;

import com.platform.framework.error.GlobalExceptionHandler;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Default stateless OAuth2 JWT Resource Server security configuration.
 */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnClass({SecurityFilterChain.class, HttpSecurity.class})
@EnableMethodSecurity
@EnableConfigurationProperties(FrameworkSecurityProperties.class)
public class JwtSecurityAutoConfiguration {

    private static final List<String> DEFAULT_PUBLIC_PATHS = List.of(
            "/actuator/health/**",
            "/actuator/info",
            "/actuator/prometheus",
            "/v3/api-docs/**",
            "/swagger-ui/**",
            "/swagger-ui.html"
    );

    @Bean
    @ConditionalOnMissingBean(SecurityFilterChain.class)
    public SecurityFilterChain frameworkSecurityFilterChain(
            HttpSecurity http,
            FrameworkSecurityProperties properties
    ) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS));

        if (!properties.isEnabled()) {
            http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
            return http.build();
        }

        List<String> permitAll = new ArrayList<>(DEFAULT_PUBLIC_PATHS);
        if (properties.getPublicPaths() != null) {
            permitAll.addAll(properties.getPublicPaths());
        }

        http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(permitAll.toArray(String[]::new)).permitAll()
                        .anyRequest().authenticated()
                )
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(Customizer.withDefaults()));

        return http.build();
    }

    @RestControllerAdvice
    @ConditionalOnClass(AccessDeniedException.class)
    public static class SecurityExceptionHandler {

        @ExceptionHandler(AccessDeniedException.class)
        public ProblemDetail handleAccessDenied(AccessDeniedException ex, HttpServletRequest request) {
            return GlobalExceptionHandler.buildProblemDetail(
                    HttpStatus.FORBIDDEN,
                    "Insufficient permissions to perform this action",
                    "FORBIDDEN",
                    URI.create("urn:problem-type:forbidden"),
                    request
            );
        }
    }
}
