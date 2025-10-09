package com.example.servicedemo.config;

import com.example.servicedemo.security.WorkloadIdentityTokenService;
import org.springframework.boot.web.client.RestClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * Configuration for REST client customization and authentication.
 *
 * <p>This configuration provides customization for all REST clients in the application,
 * including automatic Google Cloud Workload Identity authentication and standard headers.</p>
 *
 * @author Service Demo Team
 * @version 1.0
 * @since 1.0
 */
@Configuration
public class RestClientConfig {

    private final WorkloadIdentityTokenService tokenService;

    /**
     * Constructs the REST client configuration with Workload Identity token service.
     *
     * @param tokenService service for Workload Identity token management
     */
    public RestClientConfig(WorkloadIdentityTokenService tokenService) {
        this.tokenService = tokenService;
    }

    /**
     * Provides a REST client customizer that adds authentication and default headers.
     *
     * <p>This customizer:</p>
     * <ul>
     *   <li>Adds a User-Agent header identifying this service</li>
     *   <li>Automatically includes Google Cloud Workload Identity authentication on all requests</li>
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
                        var bearerToken = tokenService.getBearerToken();
                        request.getHeaders().set("Authorization", bearerToken);
                        return execution.execute(request, body);
                    } catch (Exception e) {
                        throw new RuntimeException(
                            "Failed to add Workload Identity authentication: %s".formatted(e.getMessage()), e);
                    }
                });
    }
}