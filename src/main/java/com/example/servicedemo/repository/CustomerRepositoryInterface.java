package com.example.servicedemo.repository;

import com.example.servicedemo.model.Customer;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Repository interface for Customer entity data access operations.
 *
 * <p>This repository provides data access methods for customer entities.
 * It defines all query methods for specific business requirements.</p>
 *
 * <p>Available operations:</p>
 * <ul>
 *   <li>Basic CRUD operations</li>
 *   <li>Find customers by email address</li>
 *   <li>Find customers by last name</li>
 *   <li>Find customers by first and last name combination</li>
 *   <li>Count all customers in the system</li>
 *   <li>Find customers by email pattern matching</li>
 * </ul>
 *
 * @author Service Demo Team
 * @version 1.0
 * @since 1.0
 */
public interface CustomerRepositoryInterface {

    /**
     * Saves a customer entity.
     *
     * @param customer the customer to save
     * @return the saved customer
     */
    Customer save(Customer customer);

    /**
     * Finds a customer by their unique ID.
     *
     * @param id the customer ID
     * @return an Optional containing the customer if found, empty otherwise
     */
    Optional<Customer> findById(String id);

    /**
     * Checks if a customer exists with the given ID.
     *
     * @param id the customer ID
     * @return true if exists, false otherwise
     */
    boolean existsById(String id);

    /**
     * Retrieves all customers.
     *
     * @return an iterable of all customers
     */
    Iterable<Customer> findAll();

    /**
     * Counts all customers.
     *
     * @return the total number of customers
     */
    long count();

    /**
     * Deletes a customer by ID.
     *
     * @param id the customer ID
     */
    void deleteById(String id);

    /**
     * Finds a customer by their email address.
     * Email addresses are expected to be unique in the system.
     *
     * @param email the email address to search for
     * @return an Optional containing the customer if found, empty otherwise
     */
    Optional<Customer> findByEmail(String email);

    /**
     * Finds all customers with the specified last name.
     *
     * @param lastName the last name to search for
     * @return a list of customers with the matching last name, empty list if none found
     */
    List<Customer> findByLastName(String lastName);

    /**
     * Finds customers by exact first and last name match.
     *
     * @param firstName the first name to search for
     * @param lastName the last name to search for
     * @return a list of customers matching both names, empty list if none found
     */
    List<Customer> findByFirstNameAndLastName(String firstName, String lastName);

    /**
     * Counts the total number of customers in the system.
     *
     * @return the total number of customers
     */
    long countAllCustomers();

    /**
     * Finds customers by email pattern matching.
     * Useful for searching customers with email patterns like domain filtering.
     *
     * @param emailPattern the email pattern to search for (should include wildcards like %)
     * @return a list of customers with emails matching the pattern, empty list if none found
     */
    List<Customer> findByEmailPattern(String emailPattern);

    /**
     * Finds the most recently created customer.
     *
     * @return an Optional containing the most recent customer, empty if no customers exist
     */
    Optional<Customer> findMostRecentCustomer();

    /**
     * Finds customers created within a specific time range.
     *
     * @param startTime the start of the time range (inclusive)
     * @param endTime the end of the time range (inclusive)
     * @return a list of customers created within the time range, ordered by creation time
     */
    List<Customer> findCustomersCreatedBetween(LocalDateTime startTime, LocalDateTime endTime);

    /**
     * Checks if a customer exists with the given email address.
     *
     * @param email the email address to check
     * @return true if a customer exists with this email, false otherwise
     */
    boolean existsByEmail(String email);
}
