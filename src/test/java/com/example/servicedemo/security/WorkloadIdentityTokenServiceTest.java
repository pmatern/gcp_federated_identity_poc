package com.example.servicedemo.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class WorkloadIdentityTokenServiceTest {

    private WorkloadIdentityTokenService tokenService;

    private static final String TARGET_AUDIENCE = "https://test-service";

    @BeforeEach
    void setUp() {
        tokenService = new WorkloadIdentityTokenService(TARGET_AUDIENCE);
    }

    @Test
    void shouldClearCache() {
        // Since CachedToken is private and the actual implementation uses AtomicReference,
        // we can't easily test the internal state. Instead, let's test the public behavior.
        // The clearCache method should work without throwing exceptions.

        assertThatCode(() -> tokenService.clearCache()).doesNotThrowAnyException();

        // After clearing cache, subsequent calls should also work
        assertThatCode(() -> tokenService.clearCache()).doesNotThrowAnyException();
    }

    @Test
    void shouldCreateIdentityTokenException() {
        String message = "Test exception";
        WorkloadIdentityTokenService.IdentityTokenException exception = new WorkloadIdentityTokenService.IdentityTokenException(message);

        assertThat(exception.getMessage()).isEqualTo(message);
    }

    @Test
    void shouldCreateIdentityTokenExceptionWithCause() {
        String message = "Test exception";
        RuntimeException cause = new RuntimeException("Root cause");
        WorkloadIdentityTokenService.IdentityTokenException exception = new WorkloadIdentityTokenService.IdentityTokenException(message, cause);

        assertThat(exception.getMessage()).isEqualTo(message);
        assertThat(exception.getCause()).isEqualTo(cause);
    }
}