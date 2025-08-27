package com.example.servicedemo.service;

import com.example.servicedemo.client.CustomerJoinClient;
import com.example.servicedemo.exception.CustomerAlreadyExistsException;
import com.example.servicedemo.exception.CustomerNotFoundException;
import com.example.servicedemo.metrics.CustomerMetrics;
import com.example.servicedemo.model.Customer;
import com.example.servicedemo.repository.CustomerRepository;
import com.example.servicedemo.metrics.CustomerMetrics.OperationType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Service class for customer business operations.
 * 
 * <p>This service provides comprehensive customer management capabilities including
 * CRUD operations, validation, and integration with external services. All operations
 * are transactional and include comprehensive metrics collection.</p>
 * 
 * <p>Key features:</p>
 * <ul>
 *   <li>Customer creation with duplicate email validation</li>
 *   <li>Customer retrieval by ID or email</li>
 *   <li>Customer updates with smart join identifier management</li>
 *   <li>Customer deletion with existence validation</li>
 *   <li>Integration with customer join service for external identifiers</li>
 *   <li>Comprehensive metrics collection for all operations</li>
 * </ul>
 * 
 * @author Service Demo Team
 * @version 1.0
 * @since 1.0
 */
@Service
@Transactional
public class CustomerService {

    private static final Logger logger = LoggerFactory.getLogger(CustomerService.class);

    private final CustomerRepository customerRepository;
    private final CustomerJoinClient customerJoinClient;
    private final CustomerMetrics customerMetrics;

    /**
     * Constructs a new CustomerService with required dependencies.
     * 
     * @param customerRepository repository for customer data access
     * @param customerJoinClient client for external join service integration
     * @param customerMetrics metrics collection service
     */
    @Autowired
    public CustomerService(CustomerRepository customerRepository, 
                         CustomerJoinClient customerJoinClient,
                         CustomerMetrics customerMetrics) {
        this.customerRepository = customerRepository;
        this.customerJoinClient = customerJoinClient;
        this.customerMetrics = customerMetrics;
    }

    /**
     * Creates a new customer in the system.
     * 
     * <p>This method performs the following operations:</p>
     * <ul>
     *   <li>Validates that the email is not already in use</li>
     *   <li>Generates a unique customer ID</li>
     *   <li>Sets creation and update timestamps</li>
     *   <li>Retrieves a join identifier from the external service</li>
     *   <li>Persists the customer to the database</li>
     * </ul>
     * 
     * @param customer the customer data to create (email must be unique)
     * @return the created customer with generated ID and timestamps
     * @throws CustomerAlreadyExistsException if a customer with the same email already exists
     */
    public Customer createCustomer(Customer customer) {
        Objects.requireNonNull(customer, "Customer cannot be null");
        Objects.requireNonNull(customer.getEmail(), "Customer email cannot be null");
        
        return customerMetrics.timeExecution(OperationType.SERVICE_CREATE, () -> {
            logger.info("Creating new customer with email: {}", customer.getEmail());

            if (customerRepository.findByEmail(customer.getEmail()).isPresent()) {
                logger.warn("Customer with email {} already exists", customer.getEmail());
                throw CustomerAlreadyExistsException.byEmail(customer.getEmail());
            }

            customer.setCustomerId(UUID.randomUUID().toString());
            final var now = LocalDateTime.now();
            customer.setCreatedAt(now);
            customer.setUpdatedAt(now);

            final var joinIdentifier = customerJoinClient.getJoinIdentifier(customer.getEmail());
            customer.setJoinIdentifier(joinIdentifier);

            final var savedCustomer = customerRepository.save(customer);
            customerMetrics.incrementCreated();

            logger.info("Successfully created customer with ID: {}", savedCustomer.getCustomerId());
            return savedCustomer;
        });
    }

    /**
     * Finds a customer by their unique ID.
     * 
     * @param customerId the unique customer identifier
     * @return an Optional containing the customer if found, empty otherwise
     */
    public Optional<Customer> findById(String customerId) {
        Objects.requireNonNull(customerId, "Customer ID cannot be null");
        
        return customerMetrics.timeExecution(OperationType.SERVICE_FIND_BY_ID, () -> {
            logger.debug("Finding customer by ID: {}", customerId);
            return customerRepository.findById(customerId);
        });
    }

    /**
     * Retrieves all customers from the system.
     * 
     * @return a list of all customers, empty list if none exist
     */
    public List<Customer> findAllCustomers() {
        return customerMetrics.timeExecution(OperationType.SERVICE_FIND_ALL, () -> {
            logger.debug("Finding all customers");
            return (List<Customer>) customerRepository.findAll();
        });
    }

    /**
     * Updates an existing customer's information.
     * 
     * <p>This method performs the following operations:</p>
     * <ul>
     *   <li>Validates that the customer exists</li>
     *   <li>Updates basic customer information</li>
     *   <li>If email changed, retrieves new join identifier</li>
     *   <li>Updates the modification timestamp</li>
     *   <li>Persists changes to the database</li>
     * </ul>
     * 
     * @param customerId the ID of the customer to update
     * @param updatedCustomer the updated customer information
     * @return the updated customer
     * @throws CustomerNotFoundException if no customer exists with the given ID
     */
    public Customer updateCustomer(String customerId, Customer updatedCustomer) {
        Objects.requireNonNull(customerId, "Customer ID cannot be null");
        Objects.requireNonNull(updatedCustomer, "Updated customer data cannot be null");
        
        return customerMetrics.timeExecution(OperationType.SERVICE_UPDATE, () -> {
            logger.info("Updating customer with ID: {}", customerId);

            final var existingCustomer = customerRepository.findById(customerId)
                    .orElseThrow(() -> {
                        logger.warn("Customer with ID {} not found for update", customerId);
                        return CustomerNotFoundException.byId(customerId);
                    });
            
            // Only update join identifier if email has changed
            var hasEmailChanged = !existingCustomer.getEmail().equals(updatedCustomer.getEmail());
            if (hasEmailChanged) {
                existingCustomer.setEmail(updatedCustomer.getEmail());
                var joinIdentifier = customerJoinClient.getJoinIdentifier(updatedCustomer.getEmail());
                existingCustomer.setJoinIdentifier(joinIdentifier);
            }
            
            // Update all other fields
            existingCustomer.setFirstName(updatedCustomer.getFirstName());
            existingCustomer.setLastName(updatedCustomer.getLastName());
            existingCustomer.setPhoneNumber(updatedCustomer.getPhoneNumber());
            existingCustomer.setUpdatedAt(LocalDateTime.now());

            final var savedCustomer = customerRepository.save(existingCustomer);
            customerMetrics.incrementUpdated();

            logger.info("Successfully updated customer with ID: {}", customerId);
            return savedCustomer;
        });
    }

    /**
     * Deletes a customer from the system.
     * 
     * @param customerId the ID of the customer to delete
     * @throws CustomerNotFoundException if no customer exists with the given ID
     */
    public void deleteCustomer(String customerId) {
        Objects.requireNonNull(customerId, "Customer ID cannot be null");
        
        customerMetrics.timeExecution(OperationType.SERVICE_DELETE, () -> {
            logger.info("Deleting customer with ID: {}", customerId);

            if (!customerRepository.existsById(customerId)) {
                logger.warn("Customer with ID {} not found for deletion", customerId);
                throw CustomerNotFoundException.byId(customerId);
            }

            customerRepository.deleteById(customerId);
            customerMetrics.incrementDeleted();

            logger.info("Successfully deleted customer with ID: {}", customerId);
        });
    }

    /**
     * Finds a customer by their email address.
     * 
     * @param email the email address to search for
     * @return an Optional containing the customer if found, empty otherwise
     */
    public Optional<Customer> findByEmail(String email) {
        Objects.requireNonNull(email, "Email cannot be null");
        
        return customerMetrics.timeExecution(OperationType.SERVICE_FIND_BY_EMAIL, () -> {
            logger.debug("Finding customer by email: {}", email);
            return customerRepository.findByEmail(email);
        });
    }

    /**
     * Gets the total count of customers in the system.
     * 
     * @return the total number of customers
     */
    public long getCustomerCount() {
        return customerMetrics.timeExecution(OperationType.SERVICE_COUNT, () -> {
            logger.debug("Getting total customer count");
            return customerRepository.countAllCustomers();
        });
    }
}