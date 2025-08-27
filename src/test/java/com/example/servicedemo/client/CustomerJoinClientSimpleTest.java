package com.example.servicedemo.client;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

class CustomerJoinClientSimpleTest {

    private static final String TEST_EMAIL = "test@example.com";
    private static final String TEST_IDENTIFIER = "join-123";

    @Test
    void shouldCreateCustomerJoinRequestWithConstructor() {
        CustomerJoinClient.CustomerJoinRequest request = new CustomerJoinClient.CustomerJoinRequest(TEST_EMAIL);

        assertThat(request.email()).isEqualTo(TEST_EMAIL);
    }

    @Test
    void shouldCreateCustomerJoinResponseWithConstructor() {
        CustomerJoinClient.CustomerJoinResponse response = new CustomerJoinClient.CustomerJoinResponse(TEST_IDENTIFIER);

        assertThat(response.identifier()).isEqualTo(TEST_IDENTIFIER);
    }

    @Test
    void shouldTestRecordEquality() {
        final var request1 = new CustomerJoinClient.CustomerJoinRequest(TEST_EMAIL);
        final var request2 = new CustomerJoinClient.CustomerJoinRequest(TEST_EMAIL);
        final var response1 = new CustomerJoinClient.CustomerJoinResponse(TEST_IDENTIFIER);
        final var response2 = new CustomerJoinClient.CustomerJoinResponse(TEST_IDENTIFIER);

        assertThat(request1).isEqualTo(request2);
        assertThat(response1).isEqualTo(response2);
        assertThat(request1.toString()).contains(TEST_EMAIL);
        assertThat(response1.toString()).contains(TEST_IDENTIFIER);
    }

    @Test
    void shouldCreateCustomerJoinServiceException() {
        String message = "Test exception";
        CustomerJoinClient.CustomerJoinServiceException exception = 
                new CustomerJoinClient.CustomerJoinServiceException(message);

        assertThat(exception.getMessage()).isEqualTo(message);
    }

    @Test
    void shouldCreateCustomerJoinServiceExceptionWithCause() {
        String message = "Test exception";
        RuntimeException cause = new RuntimeException("Root cause");
        CustomerJoinClient.CustomerJoinServiceException exception = 
                new CustomerJoinClient.CustomerJoinServiceException(message, cause);

        assertThat(exception.getMessage()).isEqualTo(message);
        assertThat(exception.getCause()).isEqualTo(cause);
    }
}