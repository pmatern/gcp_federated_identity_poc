package com.example.servicedemo.config;

import com.example.servicedemo.security.JwtSvidService;
import org.springframework.boot.web.client.RestClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * Configuration for REST client customization and authentication.
 * 
 * <p>This configuration provides customization for all REST clients in the application,
 * including automatic JWT-SVID authentication and standard headers.</p>
 * 
 * @author Service Demo Team
 * @version 1.0
 * @since 1.0
 */
@Configuration
public class RestClientConfig {

    private final JwtSvidService jwtSvidService;

    /**
     * Constructs the REST client configuration with JWT-SVID service.
     * 
     * @param jwtSvidService service for JWT-SVID token management
     */
    public RestClientConfig(JwtSvidService jwtSvidService) {
        this.jwtSvidService = jwtSvidService;
    }

    /**
     * Provides a REST client customizer that adds authentication and default headers.
     * 
     * <p>This customizer:</p>
     * <ul>
     *   <li>Adds a User-Agent header identifying this service</li>
     *   <li>Automatically includes JWT-SVID authentication on all requests</li>
     * </ul>
     * 
     * @return a REST client customizer
     */
    @Bean
    public RestClientCustomizer restClientCustomizer() {
        return restClientBuilder -> restClientBuilder
                .defaultHeaders(headers -> {
                    headers.add("User-Agent", "ServiceDemo/1.0");
                    headers.add("Accept", "application/json");
                })
                .requestInterceptor((request, body, execution) -> {
                    try {
                        var bearerToken = jwtSvidService.getBearerToken();
                        request.getHeaders().set("Authorization", bearerToken);
                        return execution.execute(request, body);
                    } catch (Exception e) {
                        throw new RuntimeException(
                            "Failed to add JWT-SVID authentication: %s".formatted(e.getMessage()), e);
                    }
                });
    }
}