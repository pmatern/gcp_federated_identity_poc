package com.example.servicedemo.controller;

import com.example.servicedemo.exception.CustomerAlreadyExistsException;
import com.example.servicedemo.exception.CustomerNotFoundException;
import com.example.servicedemo.metrics.CustomerMetrics;
import com.example.servicedemo.model.Customer;
import com.example.servicedemo.service.CustomerService;
import com.example.servicedemo.metrics.CustomerMetrics.OperationType;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

/**
 * REST controller for customer management operations.
 * 
 * <p>This controller provides a complete REST API for customer management,
 * including CRUD operations, search functionality, and health checks. All
 * endpoints are instrumented with metrics and include comprehensive error handling.</p>
 * 
 * <p>Available endpoints:</p>
 * <ul>
 *   <li>POST /api/customers - Create a new customer</li>
 *   <li>GET /api/customers/{id} - Get customer by ID</li>
 *   <li>GET /api/customers - Get all customers</li>
 *   <li>PUT /api/customers/{id} - Update customer</li>
 *   <li>DELETE /api/customers/{id} - Delete customer</li>
 *   <li>GET /api/customers/search?email= - Search by email</li>
 *   <li>GET /api/customers/count - Get customer count</li>
 *   <li>GET /api/customers/health - Health check</li>
 * </ul>
 * 
 * @author Service Demo Team
 * @version 1.0
 * @since 1.0
 */
@RestController
@RequestMapping("/api/customers")
@CrossOrigin(origins = "*")
public class CustomerController {

    private static final Logger logger = LoggerFactory.getLogger(CustomerController.class);

    private final CustomerService customerService;
    private final CustomerMetrics customerMetrics;

    /**
     * Constructs a new CustomerController with required dependencies.
     * 
     * @param customerService service for customer business operations
     * @param customerMetrics metrics collection service
     */
    @Autowired
    public CustomerController(CustomerService customerService, CustomerMetrics customerMetrics) {
        this.customerService = customerService;
        this.customerMetrics = customerMetrics;
    }

    /**
     * Creates a new customer.
     * 
     * @param customer the customer data to create (validated)
     * @return ResponseEntity with created customer and 201 status, or appropriate error status
     */
    @PostMapping
    public ResponseEntity<Customer> createCustomer(@Valid @RequestBody Customer customer) {
        return customerMetrics.timeExecution(OperationType.CONTROLLER_CREATE, () -> {
            try {
                logger.info("REST request to create customer with email: {}", customer.getEmail());
                
                var createdCustomer = customerService.createCustomer(customer);
                return ResponseEntity.status(HttpStatus.CREATED).body(createdCustomer);
            } catch (CustomerAlreadyExistsException e) {
                logger.warn("Customer creation failed - duplicate email: {}", e.getMessage());
                throw e; // Let GlobalExceptionHandler handle this
            } catch (Exception e) {
                logger.error("Unexpected error creating customer: {}", e.getMessage(), e);
                throw e; // Let GlobalExceptionHandler handle this
            }
        });
    }

    /**
     * Retrieves a customer by their ID.
     * 
     * @param customerId the unique customer identifier
     * @return ResponseEntity with customer data and 200 status, or 404 if not found
     */
    @GetMapping("/{customerId}")
    public ResponseEntity<Customer> getCustomerById(@PathVariable String customerId) {
        return customerMetrics.timeExecution(OperationType.CONTROLLER_GET_BY_ID, () -> {
            logger.debug("REST request to get customer by ID: {}", customerId);
            
            var customerOpt = customerService.findById(customerId);
            return customerOpt.map(ResponseEntity::ok)
                          .orElseThrow(() -> CustomerNotFoundException.byId(customerId));
        });
    }

    /**
     * Retrieves all customers.
     * 
     * @return ResponseEntity with list of all customers and 200 status
     */
    @GetMapping
    public ResponseEntity<List<Customer>> getAllCustomers() {
        return customerMetrics.timeExecution(OperationType.CONTROLLER_GET_ALL, () -> {
            try {
                logger.debug("REST request to get all customers");
                
                var customers = customerService.findAllCustomers();
                return ResponseEntity.ok(customers);
            } catch (Exception e) {
                logger.error("Error retrieving customers: {}", e.getMessage(), e);
                throw e; // Let GlobalExceptionHandler handle this
            }
        });
    }

    /**
     * Updates an existing customer.
     * 
     * @param customerId the ID of the customer to update
     * @param customer the updated customer data (validated)
     * @return ResponseEntity with updated customer and 200 status, or 404 if not found
     */
    @PutMapping("/{customerId}")
    public ResponseEntity<Customer> updateCustomer(@PathVariable String customerId, 
                                                   @Valid @RequestBody Customer customer) {
        return customerMetrics.timeExecution(OperationType.CONTROLLER_UPDATE, () -> {
            try {
                logger.info("REST request to update customer with ID: {}", customerId);
                
                var updatedCustomer = customerService.updateCustomer(customerId, customer);
                return ResponseEntity.ok(updatedCustomer);
            } catch (CustomerNotFoundException e) {
                logger.warn("Customer update failed - not found: {}", e.getMessage());
                throw e; // Let GlobalExceptionHandler handle this
            } catch (Exception e) {
                logger.error("Unexpected error updating customer: {}", e.getMessage(), e);
                throw e; // Let GlobalExceptionHandler handle this
            }
        });
    }

    /**
     * Deletes a customer by their ID.
     * 
     * @param customerId the ID of the customer to delete
     * @return ResponseEntity with 204 No Content status, or 404 if not found
     */
    @DeleteMapping("/{customerId}")
    public ResponseEntity<Void> deleteCustomer(@PathVariable String customerId) {
        return customerMetrics.timeExecution(OperationType.CONTROLLER_DELETE, () -> {
            try {
                logger.info("REST request to delete customer with ID: {}", customerId);
                
                customerService.deleteCustomer(customerId);
                return ResponseEntity.noContent().build();
            } catch (CustomerNotFoundException e) {
                logger.warn("Customer deletion failed - not found: {}", e.getMessage());
                throw e; // Let GlobalExceptionHandler handle this
            } catch (Exception e) {
                logger.error("Unexpected error deleting customer: {}", e.getMessage(), e);
                throw e; // Let GlobalExceptionHandler handle this
            }
        });
    }

    /**
     * Searches for a customer by email address.
     * 
     * @param email the email address to search for
     * @return ResponseEntity with customer data and 200 status, or 404 if not found
     */
    @GetMapping("/search")
    public ResponseEntity<Customer> getCustomerByEmail(@RequestParam String email) {
        return customerMetrics.timeExecution(OperationType.CONTROLLER_SEARCH, () -> {
            logger.debug("REST request to search customer by email: {}", email);
            
            var customerOpt = customerService.findByEmail(email);
            return customerOpt.map(ResponseEntity::ok)
                          .orElseThrow(() -> CustomerNotFoundException.byEmail(email));
        });
    }

    /**
     * Gets the total count of customers in the system.
     * 
     * @return ResponseEntity with customer count and 200 status
     */
    @GetMapping("/count")
    public ResponseEntity<Long> getCustomerCount() {
        return customerMetrics.timeExecution(OperationType.CONTROLLER_COUNT, () -> {
            try {
                logger.debug("REST request to get customer count");
                
                var count = customerService.getCustomerCount();
                return ResponseEntity.ok(count);
            } catch (Exception e) {
                logger.error("Error getting customer count: {}", e.getMessage(), e);
                throw e; // Let GlobalExceptionHandler handle this
            }
        });
    }

    /**
     * Health check endpoint for the customer service.
     * 
     * @return ResponseEntity with health status message and 200 status
     */
    @GetMapping("/health")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("Customer service is healthy");
    }
}