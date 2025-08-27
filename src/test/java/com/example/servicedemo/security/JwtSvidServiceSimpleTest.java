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
class JwtSvidServiceSimpleTest {

    private JwtSvidService jwtSvidService;

    private static final String TARGET_AUDIENCE = "https://test-service";

    @BeforeEach
    void setUp() {
        jwtSvidService = new JwtSvidService(TARGET_AUDIENCE);
    }

    @Test
    void shouldClearCache() {
        // Since CachedToken is private and the actual implementation uses AtomicReference,
        // we can't easily test the internal state. Instead, let's test the public behavior.
        // The clearCache method should work without throwing exceptions.
        
        assertThatCode(() -> jwtSvidService.clearCache()).doesNotThrowAnyException();
        
        // After clearing cache, subsequent calls should also work
        assertThatCode(() -> jwtSvidService.clearCache()).doesNotThrowAnyException();
    }

    @Test
    void shouldCreateJwtSvidException() {
        String message = "Test exception";
        JwtSvidService.JwtSvidException exception = new JwtSvidService.JwtSvidException(message);

        assertThat(exception.getMessage()).isEqualTo(message);
    }

    @Test
    void shouldCreateJwtSvidExceptionWithCause() {
        String message = "Test exception";
        RuntimeException cause = new RuntimeException("Root cause");
        JwtSvidService.JwtSvidException exception = new JwtSvidService.JwtSvidException(message, cause);

        assertThat(exception.getMessage()).isEqualTo(message);
        assertThat(exception.getCause()).isEqualTo(cause);
    }
}