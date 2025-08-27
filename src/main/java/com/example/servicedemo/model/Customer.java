package com.example.servicedemo.model;

import com.google.cloud.spring.data.spanner.core.mapping.Column;
import com.google.cloud.spring.data.spanner.core.mapping.PrimaryKey;
import com.google.cloud.spring.data.spanner.core.mapping.Table;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Entity representing a customer in the system.
 * 
 * <p>This class maps to the 'customers' table in Google Cloud Spanner and includes
 * comprehensive validation annotations for data integrity. It provides a complete
 * representation of customer data with proper encapsulation and utility methods.</p>
 * 
 * <p>The customer entity supports:</p>
 * <ul>
 *   <li>Unique identification via customer ID</li>
 *   <li>Contact information with validation</li>
 *   <li>Automatic timestamp management for audit trails</li>
 *   <li>Integration with external join services via join identifier</li>
 * </ul>
 * 
 * @author Service Demo Team
 * @version 1.0
 * @since 1.0
 */
@Table(name = "customers")
public class Customer {

    @PrimaryKey
    @Column(name = "customer_id")
    private String customerId;

    @Column(name = "first_name")
    @NotBlank(message = "First name is required")
    @Size(max = 50, message = "First name must not exceed 50 characters")
    private String firstName;

    @Column(name = "last_name")
    @NotBlank(message = "Last name is required")
    @Size(max = 50, message = "Last name must not exceed 50 characters")
    private String lastName;

    @Column(name = "email")
    @NotBlank(message = "Email is required")
    @Email(message = "Email should be valid")
    @Size(max = 100, message = "Email must not exceed 100 characters")
    private String email;

    @Column(name = "phone_number")
    @Size(max = 20, message = "Phone number must not exceed 20 characters")
    private String phoneNumber;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "join_identifier")
    private String joinIdentifier;

    /**
     * Default constructor for JPA and serialization frameworks.
     */
    public Customer() {
        // Default constructor for frameworks
    }

    /**
     * Constructor for creating a new customer with basic information.
     * Automatically sets creation and update timestamps.
     * 
     * @param customerId the unique identifier for the customer
     * @param firstName the customer's first name
     * @param lastName the customer's last name
     * @param email the customer's email address
     * @param phoneNumber the customer's phone number
     */
    public Customer(String customerId, String firstName, String lastName, String email, String phoneNumber) {
        this.customerId = customerId;
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.phoneNumber = phoneNumber;
        var now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    /**
     * Gets the unique customer identifier.
     * 
     * @return the customer ID
     */
    public String getCustomerId() {
        return customerId;
    }

    /**
     * Sets the unique customer identifier.
     * 
     * @param customerId the customer ID to set
     */
    public void setCustomerId(String customerId) {
        this.customerId = customerId;
    }

    /**
     * Gets the customer's first name.
     * 
     * @return the first name
     */
    public String getFirstName() {
        return firstName;
    }

    /**
     * Sets the customer's first name.
     * 
     * @param firstName the first name to set
     */
    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    /**
     * Gets the customer's last name.
     * 
     * @return the last name
     */
    public String getLastName() {
        return lastName;
    }

    /**
     * Sets the customer's last name.
     * 
     * @param lastName the last name to set
     */
    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    /**
     * Gets the customer's email address.
     * 
     * @return the email address
     */
    public String getEmail() {
        return email;
    }

    /**
     * Sets the customer's email address.
     * 
     * @param email the email address to set
     */
    public void setEmail(String email) {
        this.email = email;
    }

    /**
     * Gets the customer's phone number.
     * 
     * @return the phone number, may be null
     */
    public String getPhoneNumber() {
        return phoneNumber;
    }

    /**
     * Sets the customer's phone number.
     * 
     * @param phoneNumber the phone number to set, may be null
     */
    public void setPhoneNumber(String phoneNumber) {
        this.phoneNumber = phoneNumber;
    }

    /**
     * Gets the timestamp when the customer was created.
     * 
     * @return the creation timestamp
     */
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    /**
     * Sets the timestamp when the customer was created.
     * 
     * @param createdAt the creation timestamp to set
     */
    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    /**
     * Gets the timestamp when the customer was last updated.
     * 
     * @return the last update timestamp
     */
    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    /**
     * Sets the timestamp when the customer was last updated.
     * 
     * @param updatedAt the last update timestamp to set
     */
    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    /**
     * Gets the join identifier used for external service integration.
     * 
     * @return the join identifier, may be null
     */
    public String getJoinIdentifier() {
        return joinIdentifier;
    }

    /**
     * Sets the join identifier used for external service integration.
     * 
     * @param joinIdentifier the join identifier to set, may be null
     */
    public void setJoinIdentifier(String joinIdentifier) {
        this.joinIdentifier = joinIdentifier;
    }

    /**
     * Checks equality based on customer ID.
     * Two customers are considered equal if they have the same customer ID.
     * 
     * @param o the object to compare with
     * @return true if the objects are equal, false otherwise
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        var customer = (Customer) o;
        return Objects.equals(customerId, customer.customerId);
    }

    /**
     * Returns a hash code based on the customer ID.
     * 
     * @return the hash code for this customer
     */
    @Override
    public int hashCode() {
        return Objects.hash(customerId);
    }

    /**
     * Returns a string representation of the customer.
     * 
     * @return a detailed string representation including all customer fields
     */
    @Override
    public String toString() {
        return """
               Customer{customerId='%s', firstName='%s', lastName='%s', \
               email='%s', phoneNumber='%s', createdAt=%s, updatedAt=%s, \
               joinIdentifier='%s'}""".formatted(
                   customerId, firstName, lastName, email, 
                   phoneNumber, createdAt, updatedAt, joinIdentifier);
    }

    /**
     * Creates a new CustomerBuilder for fluent customer construction.
     * 
     * @return a new CustomerBuilder instance
     */
    public static CustomerBuilder builder() {
        return new CustomerBuilder();
    }

    /**
     * Builder class for creating Customer instances with a fluent API.
     * Provides a clean way to construct customers with optional parameters.
     */
    public static class CustomerBuilder {
        private String customerId;
        private String firstName;
        private String lastName;
        private String email;
        private String phoneNumber;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
        private String joinIdentifier;

        private CustomerBuilder() {
            // Private constructor to enforce factory method usage
        }

        /**
         * Sets the customer ID.
         * 
         * @param customerId the customer ID
         * @return this builder instance
         */
        public CustomerBuilder customerId(String customerId) {
            this.customerId = customerId;
            return this;
        }

        /**
         * Sets the first name.
         * 
         * @param firstName the first name
         * @return this builder instance
         */
        public CustomerBuilder firstName(String firstName) {
            this.firstName = firstName;
            return this;
        }

        /**
         * Sets the last name.
         * 
         * @param lastName the last name
         * @return this builder instance
         */
        public CustomerBuilder lastName(String lastName) {
            this.lastName = lastName;
            return this;
        }

        /**
         * Sets the email address.
         * 
         * @param email the email address
         * @return this builder instance
         */
        public CustomerBuilder email(String email) {
            this.email = email;
            return this;
        }

        /**
         * Sets the phone number.
         * 
         * @param phoneNumber the phone number
         * @return this builder instance
         */
        public CustomerBuilder phoneNumber(String phoneNumber) {
            this.phoneNumber = phoneNumber;
            return this;
        }

        /**
         * Sets the creation timestamp.
         * 
         * @param createdAt the creation timestamp
         * @return this builder instance
         */
        public CustomerBuilder createdAt(LocalDateTime createdAt) {
            this.createdAt = createdAt;
            return this;
        }

        /**
         * Sets the update timestamp.
         * 
         * @param updatedAt the update timestamp
         * @return this builder instance
         */
        public CustomerBuilder updatedAt(LocalDateTime updatedAt) {
            this.updatedAt = updatedAt;
            return this;
        }

        /**
         * Sets the join identifier.
         * 
         * @param joinIdentifier the join identifier
         * @return this builder instance
         */
        public CustomerBuilder joinIdentifier(String joinIdentifier) {
            this.joinIdentifier = joinIdentifier;
            return this;
        }

        /**
         * Builds and returns a new Customer instance.
         * 
         * @return a new Customer with the configured properties
         */
        public Customer build() {
            var customer = new Customer();
            customer.customerId = this.customerId;
            customer.firstName = this.firstName;
            customer.lastName = this.lastName;
            customer.email = this.email;
            customer.phoneNumber = this.phoneNumber;
            customer.createdAt = this.createdAt;
            customer.updatedAt = this.updatedAt;
            customer.joinIdentifier = this.joinIdentifier;
            return customer;
        }
    }
}