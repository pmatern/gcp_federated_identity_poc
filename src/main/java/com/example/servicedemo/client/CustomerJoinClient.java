package com.example.servicedemo.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Client for integrating with the external customer join service.
 * 
 * <p>This client handles communication with an external service that provides
 * join identifiers for customers. Join identifiers are used for linking customers
 * across different systems or services.</p>
 * 
 * <p>Features:</p>
 * <ul>
 *   <li>REST client integration with configurable base URL</li>
 *   <li>Automatic JWT-SVID authentication via RestClient configuration</li>
 *   <li>Comprehensive error handling with custom exceptions</li>
 *   <li>Request/response DTOs for type safety</li>
 * </ul>
 * 
 * @author Service Demo Team
 * @version 1.0
 * @since 1.0
 */
@Component
public class CustomerJoinClient {

    private static final Logger logger = LoggerFactory.getLogger(CustomerJoinClient.class);

    private final RestClient restClient;

    /**
     * Constructs a new CustomerJoinClient with the configured base URL.
     * 
     * @param customerJoinBaseUrl the base URL for the customer join service
     * @param restClientBuilder pre-configured REST client builder with authentication
     */
    public CustomerJoinClient(@Value("${app.customer-join.base-url:http://localhost:9090}") String customerJoinBaseUrl,
                              RestClient.Builder restClientBuilder) {
        this.restClient = restClientBuilder
                .baseUrl(customerJoinBaseUrl)
                .build();
    }

    /**
     * Retrieves a join identifier for the specified email address.
     * 
     * <p>This method calls the external customer join service to obtain a unique
     * identifier that can be used to link the customer across different systems.</p>
     * 
     * @param email the email address to get a join identifier for
     * @return the join identifier string
     * @throws CustomerJoinServiceException if the service call fails or returns invalid data
     */
    public String getJoinIdentifier(String email) {
        try {
            logger.info("Calling customerjoin service for email: {}", email);
            
            var request = new CustomerJoinRequest(email);
            var response = restClient.post()
                    .uri("/api/join")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(CustomerJoinResponse.class);

            return switch (response) {
                case null -> {
                    logger.warn("Received null response from customerjoin service for email: {}", email);
                    throw new CustomerJoinServiceException("Invalid response from customerjoin service: null response");
                }
                case CustomerJoinResponse(var identifier) when identifier == null || identifier.trim().isEmpty() -> {
                    logger.warn("Received null or empty identifier from customerjoin service for email: {}", email);
                    throw new CustomerJoinServiceException("Invalid response from customerjoin service: empty identifier");
                }
                case CustomerJoinResponse(var identifier) -> {
                    var trimmedIdentifier = identifier.trim();
                    logger.info("Successfully received join identifier for email: {}", email);
                    yield trimmedIdentifier;
                }
            };
            
        } catch (RestClientException e) {
            logger.error("Failed to call customerjoin service for email: {}", email, e);
            throw new CustomerJoinServiceException(
                "Failed to call customerjoin service for email '%s'".formatted(email), e);
        }
    }

    /**
     * Request DTO for the customer join service API.
     * Contains the email address for which to generate a join identifier.
     */
    public record CustomerJoinRequest(String email) {}

    /**
     * Response DTO from the customer join service API.
     * Contains the generated join identifier.
     */
    public record CustomerJoinResponse(String identifier) {}

    /**
     * Exception thrown when the customer join service call fails.
     * This exception wraps both communication failures and invalid responses.
     */
    public static class CustomerJoinServiceException extends RuntimeException {
        
        /**
         * Constructs a new exception with the specified message.
         * 
         * @param message the error message
         */
        public CustomerJoinServiceException(String message) {
            super(message);
        }

        /**
         * Constructs a new exception with the specified message and cause.
         * 
         * @param message the error message
         * @param cause the underlying cause
         */
        public CustomerJoinServiceException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}