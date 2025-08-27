package com.example.servicedemo.controller;

import com.example.servicedemo.exception.CustomerAlreadyExistsException;
import com.example.servicedemo.exception.CustomerNotFoundException;
import com.example.servicedemo.metrics.CustomerMetrics;
import com.example.servicedemo.model.Customer;
import com.example.servicedemo.service.CustomerService;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.Timer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.lenient;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(CustomerController.class)
class CustomerControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private CustomerService customerService;

    @MockBean
    private CustomerMetrics customerMetrics;

    @Autowired
    private ObjectMapper objectMapper;

    private Customer testCustomer;
    private Timer.Sample timerSample;

    @BeforeEach
    void setUp() {
        testCustomer = new Customer();
        testCustomer.setCustomerId("test-id");
        testCustomer.setEmail("test@example.com");
        testCustomer.setFirstName("John");
        testCustomer.setLastName("Doe");
        testCustomer.setPhoneNumber("+1234567890");
        testCustomer.setJoinIdentifier("join-123");
        testCustomer.setCreatedAt(LocalDateTime.now());
        testCustomer.setUpdatedAt(LocalDateTime.now());

        timerSample = mock(Timer.Sample.class);

        // Setup modern timeExecution mock for controller metrics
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
        
        // Keep deprecated methods for backward compatibility testing
        lenient().when(customerMetrics.startControllerCreateTimer()).thenReturn(timerSample);
        lenient().when(customerMetrics.startControllerGetByIdTimer()).thenReturn(timerSample);
        lenient().when(customerMetrics.startControllerGetAllTimer()).thenReturn(timerSample);
        lenient().when(customerMetrics.startControllerUpdateTimer()).thenReturn(timerSample);
        lenient().when(customerMetrics.startControllerDeleteTimer()).thenReturn(timerSample);
        lenient().when(customerMetrics.startControllerSearchTimer()).thenReturn(timerSample);
        lenient().when(customerMetrics.startControllerCountTimer()).thenReturn(timerSample);
    }

    @Test
    void shouldCreateCustomer() throws Exception {
        Customer newCustomer = new Customer();
        newCustomer.setEmail("new@example.com");
        newCustomer.setFirstName("Jane");
        newCustomer.setLastName("Smith");
        newCustomer.setPhoneNumber("+9876543210");

        when(customerService.createCustomer(any(Customer.class))).thenReturn(testCustomer);

        mockMvc.perform(post("/api/customers")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(newCustomer)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.customerId").value("test-id"))
                .andExpect(jsonPath("$.email").value("test@example.com"));

        verify(customerService).createCustomer(any(Customer.class));
        verify(customerMetrics).timeExecution(eq(CustomerMetrics.OperationType.CONTROLLER_CREATE), any(Supplier.class));
    }

    @Test
    void shouldReturn409WhenCreatingDuplicateCustomer() throws Exception {
        Customer newCustomer = new Customer();
        newCustomer.setEmail("existing@example.com");
        newCustomer.setFirstName("Duplicate"); // Add missing required field
        newCustomer.setLastName("Customer"); // Add missing required field
        newCustomer.setPhoneNumber("+1234567890");

        when(customerService.createCustomer(any(Customer.class)))
                .thenThrow(new CustomerAlreadyExistsException.ByEmail("existing@example.com"));

        mockMvc.perform(post("/api/customers")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(newCustomer)))
                .andExpect(status().isConflict());

        verify(customerService).createCustomer(any(Customer.class));
        verify(customerMetrics).timeExecution(eq(CustomerMetrics.OperationType.CONTROLLER_CREATE), any(Supplier.class));
    }

    @Test
    void shouldReturn400ForInvalidCustomerData() throws Exception {
        Customer invalidCustomer = new Customer();

        mockMvc.perform(post("/api/customers")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(invalidCustomer)))
                .andExpect(status().isBadRequest());

        // Note: Timer metrics are not called when validation fails before controller method execution
    }

    @Test
    void shouldGetCustomerById() throws Exception {
        when(customerService.findById("test-id")).thenReturn(Optional.of(testCustomer));

        mockMvc.perform(get("/api/customers/test-id"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerId").value("test-id"))
                .andExpect(jsonPath("$.email").value("test@example.com"));

        verify(customerService).findById("test-id");
        verify(customerMetrics).timeExecution(eq(CustomerMetrics.OperationType.CONTROLLER_GET_BY_ID), any(Supplier.class));
    }

    @Test
    void shouldReturn404WhenCustomerNotFound() throws Exception {
        when(customerService.findById("non-existent")).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/customers/non-existent"))
                .andExpect(status().isNotFound());

        verify(customerService).findById("non-existent");
        verify(customerMetrics).timeExecution(eq(CustomerMetrics.OperationType.CONTROLLER_GET_BY_ID), any(Supplier.class));
    }

    @Test
    void shouldGetAllCustomers() throws Exception {
        List<Customer> customers = Arrays.asList(testCustomer);
        when(customerService.findAllCustomers()).thenReturn(customers);

        mockMvc.perform(get("/api/customers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].customerId").value("test-id"));

        verify(customerService).findAllCustomers();
        verify(customerMetrics).timeExecution(eq(CustomerMetrics.OperationType.CONTROLLER_GET_ALL), any(Supplier.class));
    }

    @Test
    void shouldReturn500WhenGetAllCustomersFails() throws Exception {
        when(customerService.findAllCustomers()).thenThrow(new RuntimeException("Database error"));

        mockMvc.perform(get("/api/customers"))
                .andExpect(status().isInternalServerError());

        verify(customerService).findAllCustomers();
        verify(customerMetrics).timeExecution(eq(CustomerMetrics.OperationType.CONTROLLER_GET_ALL), any(Supplier.class));
    }

    @Test
    void shouldUpdateCustomer() throws Exception {
        Customer updatedCustomer = new Customer();
        updatedCustomer.setEmail("updated@example.com");
        updatedCustomer.setFirstName("Updated");
        updatedCustomer.setLastName("Name");
        updatedCustomer.setPhoneNumber("+1111111111");

        when(customerService.updateCustomer(eq("test-id"), any(Customer.class))).thenReturn(testCustomer);

        mockMvc.perform(put("/api/customers/test-id")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(updatedCustomer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerId").value("test-id"));

        verify(customerService).updateCustomer(eq("test-id"), any(Customer.class));
        verify(customerMetrics).timeExecution(eq(CustomerMetrics.OperationType.CONTROLLER_UPDATE), any(Supplier.class));
    }

    @Test
    void shouldReturn404WhenUpdatingNonExistentCustomer() throws Exception {
        Customer updatedCustomer = new Customer();
        updatedCustomer.setEmail("updated@example.com");
        updatedCustomer.setFirstName("Updated");
        updatedCustomer.setLastName("Name"); // Add missing required field
        updatedCustomer.setPhoneNumber("+1111111111");

        when(customerService.updateCustomer(eq("non-existent"), any(Customer.class)))
                .thenThrow(new CustomerNotFoundException.ById("non-existent"));

        mockMvc.perform(put("/api/customers/non-existent")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(updatedCustomer)))
                .andExpect(status().isNotFound());

        verify(customerService).updateCustomer(eq("non-existent"), any(Customer.class));
        verify(customerMetrics).timeExecution(eq(CustomerMetrics.OperationType.CONTROLLER_UPDATE), any(Supplier.class));
    }

    @Test
    void shouldDeleteCustomer() throws Exception {
        doNothing().when(customerService).deleteCustomer("test-id");

        mockMvc.perform(delete("/api/customers/test-id"))
                .andExpect(status().isNoContent());

        verify(customerService).deleteCustomer("test-id");
        verify(customerMetrics).timeExecution(eq(CustomerMetrics.OperationType.CONTROLLER_DELETE), any(Supplier.class));
    }

    @Test
    void shouldReturn404WhenDeletingNonExistentCustomer() throws Exception {
        doThrow(new CustomerNotFoundException.ById("non-existent"))
                .when(customerService).deleteCustomer("non-existent");

        mockMvc.perform(delete("/api/customers/non-existent"))
                .andExpect(status().isNotFound());

        verify(customerService).deleteCustomer("non-existent");
        verify(customerMetrics).timeExecution(eq(CustomerMetrics.OperationType.CONTROLLER_DELETE), any(Supplier.class));
    }

    @Test
    void shouldSearchCustomerByEmail() throws Exception {
        when(customerService.findByEmail("test@example.com")).thenReturn(Optional.of(testCustomer));

        mockMvc.perform(get("/api/customers/search")
                .param("email", "test@example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerId").value("test-id"))
                .andExpect(jsonPath("$.email").value("test@example.com"));

        verify(customerService).findByEmail("test@example.com");
        verify(customerMetrics).timeExecution(eq(CustomerMetrics.OperationType.CONTROLLER_SEARCH), any(Supplier.class));
    }

    @Test
    void shouldReturn404WhenSearchingNonExistentEmail() throws Exception {
        when(customerService.findByEmail("notfound@example.com")).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/customers/search")
                .param("email", "notfound@example.com"))
                .andExpect(status().isNotFound());

        verify(customerService).findByEmail("notfound@example.com");
        verify(customerMetrics).timeExecution(eq(CustomerMetrics.OperationType.CONTROLLER_SEARCH), any(Supplier.class));
    }

    @Test
    void shouldGetCustomerCount() throws Exception {
        when(customerService.getCustomerCount()).thenReturn(42L);

        mockMvc.perform(get("/api/customers/count"))
                .andExpect(status().isOk())
                .andExpect(content().string("42"));

        verify(customerService).getCustomerCount();
        verify(customerMetrics).timeExecution(eq(CustomerMetrics.OperationType.CONTROLLER_COUNT), any(Supplier.class));
    }

    @Test
    void shouldReturn500WhenGetCustomerCountFails() throws Exception {
        when(customerService.getCustomerCount()).thenThrow(new RuntimeException("Database error"));

        mockMvc.perform(get("/api/customers/count"))
                .andExpect(status().isInternalServerError());

        verify(customerService).getCustomerCount();
        verify(customerMetrics).timeExecution(eq(CustomerMetrics.OperationType.CONTROLLER_COUNT), any(Supplier.class));
    }

    @Test
    void shouldReturnHealthStatus() throws Exception {
        mockMvc.perform(get("/api/customers/health"))
                .andExpect(status().isOk())
                .andExpect(content().string("Customer service is healthy"));
    }
}