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
 * Service for retrieving and caching Google Cloud Workload Identity tokens from GCP metadata service.
 *
 * <p>This service provides Google Cloud Identity tokens (OIDC tokens) for service-to-service
 * authentication in Google Cloud environments (GKE and Cloud Run). It implements caching with
 * thread-safe access patterns to minimize metadata service calls.</p>
 *
 * <p><strong>Note:</strong> These are Google Cloud Identity tokens, not SPIFFE JWT-SVIDs.
 * They follow the OIDC standard and are issued by Google's identity provider.</p>
 *
 * <p>Key features:</p>
 * <ul>
 *   <li>Automatic token retrieval from GCP metadata service</li>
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
public class WorkloadIdentityTokenService {

    private static final Logger logger = LoggerFactory.getLogger(WorkloadIdentityTokenService.class);
    private static final String METADATA_FLAVOR_HEADER = "Metadata-Flavor";
    private static final String GOOGLE_FLAVOR = "Google";
    private static final String GCP_METADATA_URL = "http://metadata.google.internal/computeMetadata/v1/instance/service-accounts/default/identity";

    private static final int CACHE_DURATION_MINUTES = 50;

    private final RestClient metadataClient;
    private final String targetAudience;

    private final AtomicReference<CachedToken> cachedTokenRef = new AtomicReference<>();

    /**
     * Immutable container for cached identity token and its expiry.
     */
    private record CachedToken(String token, Instant expiry) {

        /**
         * Checks if this cached token is still valid.
         */
        public boolean isValid() {
            return token != null && expiry != null && Instant.now().isBefore(expiry);
        }
    }

    /**
     * Constructs a new Workload Identity token service with the specified target audience.
     *
     * @param targetAudience the target audience for identity tokens
     */
    public WorkloadIdentityTokenService(@Value("${workload.identity.target-audience:https://your-target-service}") String targetAudience) {
        logger.info("Creating WorkloadIdentityTokenService for target audience: {}", targetAudience);
        this.targetAudience = targetAudience;
        this.metadataClient = RestClient.builder()
                .baseUrl(GCP_METADATA_URL)
                .build();
    }

    /**
     * Retrieves a Google Cloud identity token, using cached value if available and not expired.
     *
     * <p>This method uses atomic operations for lock-free thread-safe caching.
     * If the cached token is expired or doesn't exist, it will retrieve
     * a new token from the GCP metadata service.</p>
     *
     * @return the identity token string
     * @throws IdentityTokenException if token retrieval fails
     */
    public String getIdentityToken() {
        return getCachedTokenOrRetrieve(() -> {
            try {
                return retrieveNewToken();
            } catch (RestClientException e) {
                logger.error("Failed to retrieve identity token from metadata service: {}", e.getMessage(), e);
                throw new IdentityTokenException(
                    "Unable to retrieve identity token for audience '%s': %s".formatted(targetAudience, e.getMessage()), e);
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
            logger.debug("Using cached identity token");
            return cachedToken.token();
        }

        // Slow path: retrieve new token
        var newToken = tokenRetriever.get();
        var newExpiry = Instant.now().plus(CACHE_DURATION_MINUTES, ChronoUnit.MINUTES);
        var newCachedToken = new CachedToken(newToken, newExpiry);

        // Atomically update the cache
        cachedTokenRef.set(newCachedToken);

        logger.debug("Successfully retrieved and cached new identity token");
        return newToken;
    }


    /**
     * Retrieves a new token from the metadata service.
     *
     * @return the new identity token
     * @throws IdentityTokenException if the retrieval fails or returns invalid data
     */
    private String retrieveNewToken() {
        logger.debug("Retrieving new identity token from GCP metadata service for audience: {}", targetAudience);

        var token = metadataClient.get()
                .uri(uriBuilder -> uriBuilder
                        .queryParam("audience", targetAudience)
                        .build())
                .header(METADATA_FLAVOR_HEADER, GOOGLE_FLAVOR)
                .retrieve()
                .body(String.class);

        if (token == null || token.trim().isEmpty()) {
            throw new IdentityTokenException("Received empty identity token from metadata service");
        }

        return token.trim();
    }

    /**
     * Retrieves an identity token formatted as a Bearer token for HTTP Authorization headers.
     *
     * @return the Bearer token string (e.g., "Bearer eyJ0eXAi...")
     * @throws IdentityTokenException if token retrieval fails
     */
    public String getBearerToken() {
        return "Bearer " + getIdentityToken();
    }

    /**
     * Clears the cached identity token, forcing retrieval of a new token on next access.
     * This is useful when you suspect the token may be invalid or when refreshing is needed.
     */
    public void clearCache() {
        cachedTokenRef.set(null);
        logger.debug("Identity token cache cleared");
    }

    /**
     * Exception thrown when identity token operations fail.
     * This includes both retrieval failures and invalid token responses.
     */
    public static class IdentityTokenException extends RuntimeException {

        /**
         * Constructs a new exception with the specified message.
         *
         * @param message the error message
         */
        public IdentityTokenException(String message) {
            super(message);
        }

        /**
         * Constructs a new exception with the specified message and cause.
         *
         * @param message the error message
         * @param cause the underlying cause
         */
        public IdentityTokenException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
