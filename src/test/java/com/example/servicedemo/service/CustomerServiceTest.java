package com.example.servicedemo.service;

import com.example.servicedemo.client.CustomerJoinClient;
import com.example.servicedemo.exception.CustomerAlreadyExistsException;
import com.example.servicedemo.exception.CustomerNotFoundException;
import com.example.servicedemo.metrics.CustomerMetrics;
import com.example.servicedemo.model.Customer;
import com.example.servicedemo.repository.CustomerRepositoryInterface;
import io.micrometer.core.instrument.Timer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Comprehensive test suite for CustomerService.
 * 
 * <p>This test class covers all business logic scenarios including:
 * happy paths, error conditions, edge cases, and integration points
 * with external services.</p>
 * 
 * @author Service Demo Team
 * @version 1.0
 * @since 1.0
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("CustomerService")
class CustomerServiceTest {

    @Mock
    private CustomerRepositoryInterface customerRepository;

    @Mock
    private CustomerJoinClient customerJoinClient;

    @Mock
    private CustomerMetrics customerMetrics;

    @Mock
    private Timer.Sample timerSample;

    private CustomerService customerService;

    private Customer testCustomer;

    @BeforeEach
    void setUp() {
        customerService = new CustomerService(customerRepository, customerJoinClient, customerMetrics);
        
        testCustomer = Customer.builder()
                .customerId("test-id")
                .email("test@example.com")
                .firstName("John")
                .lastName("Doe")
                .phoneNumber("+1234567890")
                .joinIdentifier("join-123")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        // Setup timer mock responses with lenient() to avoid strict stubbing warnings
        lenient().when(customerMetrics.startCreateTimer()).thenReturn(timerSample);
        lenient().when(customerMetrics.startFindByIdTimer()).thenReturn(timerSample);
        lenient().when(customerMetrics.startFindAllTimer()).thenReturn(timerSample);
        lenient().when(customerMetrics.startUpdateTimer()).thenReturn(timerSample);
        lenient().when(customerMetrics.startDeleteTimer()).thenReturn(timerSample);
        lenient().when(customerMetrics.startFindByEmailTimer()).thenReturn(timerSample);
        lenient().when(customerMetrics.startCountTimer()).thenReturn(timerSample);
        
        // Setup timeExecution mocking to call the actual supplier and runnable
        lenient().when(customerMetrics.timeExecution(any(CustomerMetrics.OperationType.class), any(Supplier.class)))
                .thenAnswer(invocation -> {
                    Supplier<?> supplier = invocation.getArgument(1);
                    return supplier.get();
                });
        lenient().doAnswer(invocation -> {
            Runnable runnable = invocation.getArgument(1);
            runnable.run();
            return null;
        }).when(customerMetrics).timeExecution(any(CustomerMetrics.OperationType.class), any(Runnable.class));
    }

    @Nested
    @DisplayName("Customer Creation")
    class CustomerCreationTests {

        @Test
        @DisplayName("should create customer with valid data")
        void shouldCreateCustomer() {
            // Given
            final Customer newCustomer = Customer.builder()
                    .email("new@example.com")
                    .firstName("Jane")
                    .lastName("Smith")
                    .phoneNumber("+9876543210")
                    .build();

            when(customerRepository.findByEmail("new@example.com")).thenReturn(Optional.empty());
            when(customerJoinClient.getJoinIdentifier("new@example.com")).thenReturn("join-456");
            when(customerRepository.save(any(Customer.class))).thenReturn(testCustomer);

            // When
            final Customer result = customerService.createCustomer(newCustomer);

            // Then
            assertThat(result).isNotNull();
            verify(customerRepository).findByEmail("new@example.com");
            verify(customerJoinClient).getJoinIdentifier("new@example.com");
            verify(customerRepository).save(any(Customer.class));
            verify(customerMetrics).incrementCreated();
            verify(customerMetrics).timeExecution(eq(CustomerMetrics.OperationType.SERVICE_CREATE), any(Supplier.class));
        }

        @Test
        @DisplayName("should throw CustomerAlreadyExistsException when email already exists")
        void shouldThrowExceptionWhenCreatingDuplicateCustomer() {
            // Given
            final Customer newCustomer = Customer.builder()
                    .email("existing@example.com")
                    .firstName("Jane")
                    .lastName("Smith")
                    .build();

            when(customerRepository.findByEmail("existing@example.com")).thenReturn(Optional.of(testCustomer));

            // When & Then
            assertThatThrownBy(() -> customerService.createCustomer(newCustomer))
                    .isInstanceOf(CustomerAlreadyExistsException.class)
                    .hasMessageContaining("Customer with email 'existing@example.com' already exists");

            verify(customerRepository).findByEmail("existing@example.com");
            verify(customerRepository, never()).save(any(Customer.class));
            verify(customerMetrics, never()).incrementCreated();
            verify(customerMetrics).timeExecution(eq(CustomerMetrics.OperationType.SERVICE_CREATE), any(Supplier.class));
        }
    }

    @Nested
    @DisplayName("Customer Retrieval")
    class CustomerRetrievalTests {

        @Test
        @DisplayName("should find customer by valid ID")
        void shouldFindCustomerById() {
            // Given
            when(customerRepository.findById("test-id")).thenReturn(Optional.of(testCustomer));

            // When
            final Optional<Customer> result = customerService.findById("test-id");

            // Then
            assertThat(result).isPresent()
                    .contains(testCustomer);
            verify(customerRepository).findById("test-id");
            verify(customerMetrics).timeExecution(eq(CustomerMetrics.OperationType.SERVICE_FIND_BY_ID), any(Supplier.class));
        }

        @Test
        @DisplayName("should return empty when customer ID not found")
        void shouldReturnEmptyWhenCustomerNotFound() {
            // Given
            when(customerRepository.findById("non-existent")).thenReturn(Optional.empty());

            // When
            final Optional<Customer> result = customerService.findById("non-existent");

            // Then
            assertThat(result).isEmpty();
            verify(customerRepository).findById("non-existent");
            verify(customerMetrics).timeExecution(eq(CustomerMetrics.OperationType.SERVICE_FIND_BY_ID), any(Supplier.class));
        }

        @Test
        @DisplayName("should find all customers")
        void shouldFindAllCustomers() {
            // Given
            final List<Customer> customers = Arrays.asList(testCustomer);
            when(customerRepository.findAll()).thenReturn(customers);

            // When
            final List<Customer> result = customerService.findAllCustomers();

            // Then
            assertThat(result).hasSize(1)
                    .containsExactly(testCustomer);
            verify(customerRepository).findAll();
            verify(customerMetrics).timeExecution(eq(CustomerMetrics.OperationType.SERVICE_FIND_ALL), any(Supplier.class));
        }

        @Test
        @DisplayName("should return empty list when no customers exist")
        void shouldReturnEmptyListWhenNoCustomersExist() {
            // Given
            when(customerRepository.findAll()).thenReturn(Collections.emptyList());

            // When
            final List<Customer> result = customerService.findAllCustomers();

            // Then
            assertThat(result).isEmpty();
            verify(customerRepository).findAll();
        }
    }

    @Nested
    @DisplayName("Customer Updates")
    class CustomerUpdateTests {

        @Test
        @DisplayName("should update existing customer with new data")
        void shouldUpdateExistingCustomer() {
        final var updatedCustomer = Customer.builder()
                .firstName("Updated")
                .lastName("Name")
                .email("updated@example.com")
                .phoneNumber("+1111111111")
                .build();

        final var existingCustomer = Customer.builder()
                .customerId("test-id")
                .email("old@example.com")
                .firstName("Old")
                .lastName("Name")
                .build();

        when(customerRepository.findById("test-id")).thenReturn(Optional.of(existingCustomer));
        when(customerJoinClient.getJoinIdentifier("updated@example.com")).thenReturn("new-join-id");
        when(customerRepository.save(any(Customer.class))).thenReturn(existingCustomer);

        final var result = customerService.updateCustomer("test-id", updatedCustomer);

        assertThat(result).isNotNull();
        verify(customerRepository).findById("test-id");
        verify(customerJoinClient).getJoinIdentifier("updated@example.com");
        verify(customerRepository).save(existingCustomer);
        verify(customerMetrics).incrementUpdated();
        verify(customerMetrics).timeExecution(eq(CustomerMetrics.OperationType.SERVICE_UPDATE), any(Supplier.class));
    }

    @Test
    @DisplayName("should not call join client when email unchanged")
    void shouldNotCallJoinClientWhenEmailUnchanged() {
        final var updatedCustomer = Customer.builder()
                .firstName("Updated")
                .lastName("Name")
                .email("test@example.com") // Same email
                .phoneNumber("+1111111111")
                .build();

        when(customerRepository.findById("test-id")).thenReturn(Optional.of(testCustomer));
        when(customerRepository.save(any(Customer.class))).thenReturn(testCustomer);

        final var result = customerService.updateCustomer("test-id", updatedCustomer);

        assertThat(result).isNotNull();
        verify(customerRepository).findById("test-id");
        verify(customerJoinClient, never()).getJoinIdentifier(anyString());
        verify(customerRepository).save(testCustomer);
        verify(customerMetrics).incrementUpdated();
        verify(customerMetrics).timeExecution(eq(CustomerMetrics.OperationType.SERVICE_UPDATE), any(Supplier.class));
    }

    @Test
    @DisplayName("should throw exception when updating non-existent customer")
    void shouldThrowExceptionWhenUpdatingNonExistentCustomer() {
        final var updatedCustomer = Customer.builder()
                .firstName("Updated")
                .build();

        when(customerRepository.findById("non-existent")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> customerService.updateCustomer("non-existent", updatedCustomer))
                .isInstanceOf(CustomerNotFoundException.class)
                .hasMessageContaining("Customer with ID 'non-existent' not found");

        verify(customerRepository).findById("non-existent");
        verify(customerRepository, never()).save(any(Customer.class));
        verify(customerMetrics, never()).incrementUpdated();
        verify(customerMetrics).timeExecution(eq(CustomerMetrics.OperationType.SERVICE_UPDATE), any(Supplier.class));
    }

    }

    @Nested
    @DisplayName("Customer Deletion")
    class CustomerDeletionTests {

        @Test
        @DisplayName("should delete existing customer")
        void shouldDeleteExistingCustomer() {
        when(customerRepository.existsById("test-id")).thenReturn(true);

        customerService.deleteCustomer("test-id");

        verify(customerRepository).existsById("test-id");
        verify(customerRepository).deleteById("test-id");
        verify(customerMetrics).incrementDeleted();
        verify(customerMetrics).timeExecution(eq(CustomerMetrics.OperationType.SERVICE_DELETE), any(Runnable.class));
    }

    @Test
    @DisplayName("should throw exception when deleting non-existent customer")
    void shouldThrowExceptionWhenDeletingNonExistentCustomer() {
        when(customerRepository.existsById("non-existent")).thenReturn(false);

        assertThatThrownBy(() -> customerService.deleteCustomer("non-existent"))
                .isInstanceOf(CustomerNotFoundException.class)
                .hasMessageContaining("Customer with ID 'non-existent' not found");

        verify(customerRepository).existsById("non-existent");
        verify(customerRepository, never()).deleteById(anyString());
        verify(customerMetrics, never()).incrementDeleted();
        verify(customerMetrics).timeExecution(eq(CustomerMetrics.OperationType.SERVICE_DELETE), any(Runnable.class));
    }

    }

    @Nested
    @DisplayName("Email Search")
    class EmailSearchTests {

        @Test
        @DisplayName("should find customer by email")
        void shouldFindCustomerByEmail() {
        when(customerRepository.findByEmail("test@example.com")).thenReturn(Optional.of(testCustomer));

        final var result = customerService.findByEmail("test@example.com");

        assertThat(result).isPresent()
                .contains(testCustomer);
        verify(customerRepository).findByEmail("test@example.com");
        verify(customerMetrics).timeExecution(eq(CustomerMetrics.OperationType.SERVICE_FIND_BY_EMAIL), any(Supplier.class));
        }
    }

    @Nested
    @DisplayName("Customer Count")
    class CustomerCountTests {

        @Test
        @DisplayName("should get total customer count")
        void shouldGetCustomerCount() {
        when(customerRepository.countAllCustomers()).thenReturn(42L);

        final var result = customerService.getCustomerCount();

        assertThat(result).isEqualTo(42L);
        verify(customerRepository).countAllCustomers();
        verify(customerMetrics).timeExecution(eq(CustomerMetrics.OperationType.SERVICE_COUNT), any(Supplier.class));
        }
    }
}