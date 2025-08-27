package com.example.servicedemo.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

/**
 * Service for retrieving and caching JWT-SVID tokens from GKE metadata service.
 * 
 * <p>This service provides JWT-SVID (Service Identity Document) tokens for
 * service-to-service authentication in Google Kubernetes Engine. It implements
 * caching with thread-safe access patterns to minimize metadata service calls.</p>
 * 
 * <p>Key features:</p>
 * <ul>
 *   <li>Automatic token retrieval from GKE metadata service</li>
 *   <li>Thread-safe caching with configurable expiration</li>
 *   <li>Bearer token formatting for HTTP Authorization headers</li>
 *   <li>Manual cache clearing for token refresh scenarios</li>
 * </ul>
 * 
 * @author Service Demo Team
 * @version 1.0
 * @since 1.0
 */
@Service
public class JwtSvidService {

    private static final Logger logger = LoggerFactory.getLogger(JwtSvidService.class);
    private static final String METADATA_FLAVOR_HEADER = "Metadata-Flavor";
    private static final String GOOGLE_FLAVOR = "Google";
    private static final String GKE_METADATA_URL = "http://metadata.google.internal/computeMetadata/v1/instance/service-accounts/default/identity";
    
    private static final int CACHE_DURATION_MINUTES = 50;

    private final RestClient metadataClient;
    private final String targetAudience;
    
    private final AtomicReference<CachedToken> cachedTokenRef = new AtomicReference<>();
    
    /**
     * Immutable container for cached JWT token and its expiry.
     */
    private record CachedToken(String jwt, Instant expiry) {
        
        /**
         * Checks if this cached token is still valid.
         */
        public boolean isValid() {
            return jwt != null && expiry != null && Instant.now().isBefore(expiry);
        }
    }

    /**
     * Constructs a new JWT-SVID service with the specified target audience.
     * 
     * @param targetAudience the target audience for JWT tokens
     */
    public JwtSvidService(@Value("${jwt.svid.target-audience:https://your-target-service}") String targetAudience) {
        this.targetAudience = targetAudience;
        this.metadataClient = RestClient.builder()
                .baseUrl(GKE_METADATA_URL)
                .build();
    }

    /**
     * Retrieves a JWT-SVID token, using cached value if available and not expired.
     * 
     * <p>This method uses atomic operations for lock-free thread-safe caching.
     * If the cached token is expired or doesn't exist, it will retrieve
     * a new token from the GKE metadata service.</p>
     * 
     * @return the JWT-SVID token string
     * @throws JwtSvidException if token retrieval fails
     */
    public String getJwtSvid() {
        return getCachedTokenOrRetrieve(() -> {
            try {
                return retrieveNewToken();
            } catch (RestClientException e) {
                logger.error("Failed to retrieve JWT-SVID from metadata service: {}", e.getMessage(), e);
                throw new JwtSvidException(
                    "Unable to retrieve JWT-SVID for audience '%s': %s".formatted(targetAudience, e.getMessage()), e);
            }
        });
    }
    
    /**
     * Gets cached token or retrieves a new one using lock-free atomic operations.
     */
    private String getCachedTokenOrRetrieve(Supplier<String> tokenRetriever) {
        var cachedToken = cachedTokenRef.get();
        
        // Fast path: return cached token if valid
        if (cachedToken != null && cachedToken.isValid()) {
            logger.debug("Using cached JWT-SVID");
            return cachedToken.jwt();
        }
        
        // Slow path: retrieve new token
        var newJwt = tokenRetriever.get();
        var newExpiry = Instant.now().plus(CACHE_DURATION_MINUTES, ChronoUnit.MINUTES);
        var newCachedToken = new CachedToken(newJwt, newExpiry);
        
        // Atomically update the cache
        cachedTokenRef.set(newCachedToken);
        
        logger.debug("Successfully retrieved and cached new JWT-SVID");
        return newJwt;
    }


    /**
     * Retrieves a new token from the metadata service.
     * 
     * @return the new JWT-SVID token
     * @throws JwtSvidException if the retrieval fails or returns invalid data
     */
    private String retrieveNewToken() {
        logger.debug("Retrieving new JWT-SVID from GKE metadata service for audience: {}", targetAudience);
        
        var jwt = metadataClient.get()
                .uri(uriBuilder -> uriBuilder
                        .queryParam("audience", targetAudience)
                        .build())
                .header(METADATA_FLAVOR_HEADER, GOOGLE_FLAVOR)
                .retrieve()
                .body(String.class);

        if (jwt == null || jwt.trim().isEmpty()) {
            throw new JwtSvidException("Received empty JWT-SVID from metadata service");
        }

        return jwt.trim();
    }

    /**
     * Retrieves a JWT-SVID token formatted as a Bearer token for HTTP Authorization headers.
     * 
     * @return the Bearer token string (e.g., "Bearer eyJ0eXAi...")
     * @throws JwtSvidException if token retrieval fails
     */
    public String getBearerToken() {
        return "Bearer " + getJwtSvid();
    }

    /**
     * Clears the cached JWT-SVID token, forcing retrieval of a new token on next access.
     * This is useful when you suspect the token may be invalid or when refreshing is needed.
     */
    public void clearCache() {
        cachedTokenRef.set(null);
        logger.debug("JWT-SVID cache cleared");
    }

    /**
     * Exception thrown when JWT-SVID operations fail.
     * This includes both retrieval failures and invalid token responses.
     */
    public static class JwtSvidException extends RuntimeException {
        
        /**
         * Constructs a new exception with the specified message.
         * 
         * @param message the error message
         */
        public JwtSvidException(String message) {
            super(message);
        }

        /**
         * Constructs a new exception with the specified message and cause.
         * 
         * @param message the error message
         * @param cause the underlying cause
         */
        public JwtSvidException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}