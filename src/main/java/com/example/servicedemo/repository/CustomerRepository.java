package com.example.servicedemo.repository;

import com.example.servicedemo.model.Customer;
import com.google.cloud.spring.data.spanner.repository.SpannerRepository;
import com.google.cloud.spring.data.spanner.repository.query.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository interface for Customer entity data access operations.
 * 
 * <p>This repository provides data access methods for customer entities using
 * Google Cloud Spanner as the underlying database. It extends SpannerRepository
 * to inherit basic CRUD operations and adds custom query methods for specific
 * business requirements.</p>
 * 
 * <p>Available operations:</p>
 * <ul>
 *   <li>Basic CRUD operations (inherited from SpannerRepository)</li>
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
@Repository
public interface CustomerRepository extends SpannerRepository<Customer, String> {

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
     * This method uses a custom Spanner SQL query for precise matching.
     * 
     * @param firstName the first name to search for
     * @param lastName the last name to search for
     * @return a list of customers matching both names, empty list if none found
     */
    @Query("SELECT * FROM customers WHERE first_name = @firstName AND last_name = @lastName")
    List<Customer> findByFirstNameAndLastName(@Param("firstName") String firstName, @Param("lastName") String lastName);

    /**
     * Counts the total number of customers in the system.
     * This method uses a custom Spanner SQL query for efficient counting.
     * 
     * @return the total number of customers
     */
    @Query("SELECT COUNT(*) FROM customers")
    long countAllCustomers();

    /**
     * Finds customers by email pattern matching using SQL LIKE operator.
     * Useful for searching customers with email patterns like domain filtering.
     * 
     * @param emailPattern the email pattern to search for (should include SQL wildcards like %)
     * @return a list of customers with emails matching the pattern, empty list if none found
     */
    @Query("SELECT * FROM customers WHERE email LIKE @emailPattern")
    List<Customer> findByEmailPattern(@Param("emailPattern") String emailPattern);

    /**
     * Finds the most recently created customer.
     * This method uses modern Optional return type for null safety.
     * 
     * @return an Optional containing the most recent customer, empty if no customers exist
     */
    @Query("SELECT * FROM customers ORDER BY created_at DESC LIMIT 1")
    Optional<Customer> findMostRecentCustomer();

    /**
     * Finds customers created within a specific time range.
     * Useful for analytics and reporting on customer registration patterns.
     * 
     * @param startTime the start of the time range (inclusive)
     * @param endTime the end of the time range (inclusive) 
     * @return a list of customers created within the time range, ordered by creation time
     */
    @Query("SELECT * FROM customers WHERE created_at >= @startTime AND created_at <= @endTime ORDER BY created_at")
    List<Customer> findCustomersCreatedBetween(@Param("startTime") java.time.LocalDateTime startTime, 
                                             @Param("endTime") java.time.LocalDateTime endTime);

    /**
     * Checks if a customer exists with the given email address.
     * This provides a more efficient alternative to findByEmail when only existence is needed.
     * 
     * @param email the email address to check
     * @return true if a customer exists with this email, false otherwise
     */
    @Query("SELECT COUNT(*) > 0 FROM customers WHERE email = @email")
    boolean existsByEmail(@Param("email") String email);
}