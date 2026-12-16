package com.streamflix.api.auth;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

@Configuration
public class SecurityConfig
{
    private static final String[] OPEN_PATHS = {
            "/actuator/health",
            "/error",
    };

    private static final String[] GET_OPEN_PATHS = {
            "/v1/subscriptions/plans",
            "/swagger-ui.html",
            "/swagger-ui/**",
            "/v3/api-docs/**",
            "/openapi.yaml",
    };

    private static final String[] POST_OPEN_PATHS = {
            "/v1/auth/registrations",
            "/v1/auth/verifications",
            "/v1/auth/tokens",
            "/v1/auth/password-recoveries",
            "/v1/auth/password-resets",
    };

    @Bean
    public SecurityFilterChain appChain(HttpSecurity http,
                                        AuthRepository authRepository,
                                        TokenGenerator tokenGenerator,
                                        @Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver)
    {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST, POST_OPEN_PATHS).permitAll()
                        .requestMatchers(HttpMethod.GET, GET_OPEN_PATHS).permitAll()
                        .requestMatchers(OPEN_PATHS).permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, exception) ->
                                resolver.resolveException(request, response, null, exception))
                        .accessDeniedHandler((request, response, exception) ->
                                resolver.resolveException(request, response, null, exception)))
                .addFilterBefore(new TokenAuthenticationFilter(authRepository, tokenGenerator), UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder()
    {
        return new BCryptPasswordEncoder();
    }
}
