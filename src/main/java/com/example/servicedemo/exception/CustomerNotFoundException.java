package com.example.servicedemo.exception;

/**
 * Exception thrown when a customer is not found in the system.
 * 
 * <p>This is a specialized runtime exception that indicates that a requested
 * customer could not be located using the provided identifier or search criteria.
 * It provides context-specific error messages and supports chaining with underlying
 * causes.</p>
 * 
 * <p>This class now uses sealed classes with record-based variants for better
 * type safety and pattern matching capabilities.</p>
 * 
 * @author Service Demo Team
 * @version 2.0
 * @since 1.0
 */
public sealed class CustomerNotFoundException extends RuntimeException 
    permits CustomerNotFoundException.ById, CustomerNotFoundException.ByEmail {

    /**
     * Constructs a new CustomerNotFoundException with the given message and cause.
     * 
     * @param message the error message
     * @param cause the underlying cause (can be null)
     */
    protected CustomerNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }

    /**
     * Creates a CustomerNotFoundException for a customer not found by ID.
     * 
     * @param customerId the customer ID that was not found
     * @return a new CustomerNotFoundException instance
     */
    public static CustomerNotFoundException byId(String customerId) {
        return new ById(customerId);
    }

    /**
     * Creates a CustomerNotFoundException for a customer not found by ID with a custom message.
     * 
     * @param customerId the customer ID that was not found
     * @param message the custom error message
     * @return a new CustomerNotFoundException instance
     */
    public static CustomerNotFoundException byId(String customerId, String message) {
        return new ById(customerId, message, null);
    }

    /**
     * Creates a CustomerNotFoundException for a customer not found by ID with cause.
     * 
     * @param customerId the customer ID that was not found
     * @param cause the underlying cause
     * @return a new CustomerNotFoundException instance
     */
    public static CustomerNotFoundException byId(String customerId, Throwable cause) {
        return new ById(customerId, "Customer with ID '%s' not found".formatted(customerId), cause);
    }

    /**
     * Creates a CustomerNotFoundException for a customer not found by email.
     * 
     * @param email the email that was not found
     * @return a new CustomerNotFoundException instance
     */
    public static CustomerNotFoundException byEmail(String email) {
        return new ByEmail(email);
    }

    /**
     * Creates a CustomerNotFoundException for a customer not found by email with a custom message.
     * 
     * @param email the email that was not found
     * @param message the custom error message
     * @return a new CustomerNotFoundException instance
     */
    public static CustomerNotFoundException byEmail(String email, String message) {
        return new ByEmail(email, message, null);
    }

    /**
     * Exception variant for customer not found by ID.
     * 
     * @param customerId the customer ID that was not found
     * @param message the error message
     * @param cause the underlying cause (can be null)
     */
    public static final class ById extends CustomerNotFoundException {
        private final String customerId;

        public ById(String customerId) {
            this(customerId, "Customer with ID '%s' not found".formatted(customerId), null);
        }

        public ById(String customerId, String message, Throwable cause) {
            super(message, cause);
            this.customerId = customerId;
        }

        public String customerId() {
            return customerId;
        }
    }

    /**
     * Exception variant for customer not found by email.
     * 
     * @param email the email that was not found
     * @param message the error message
     * @param cause the underlying cause (can be null)
     */
    public static final class ByEmail extends CustomerNotFoundException {
        private final String email;

        public ByEmail(String email) {
            this(email, "Customer with email '%s' not found".formatted(email), null);
        }

        public ByEmail(String email, String message, Throwable cause) {
            super(message, cause);
            this.email = email;
        }

        public String email() {
            return email;
        }
    }

    /**
     * Convenience constructor for backwards compatibility.
     * 
     * @param customerId the customer ID that was not found
     * @deprecated Use {@link #byId(String)} instead
     */
    @Deprecated(since = "2.0", forRemoval = true)
    public CustomerNotFoundException(String customerId) {
        this("Customer with ID '%s' not found".formatted(customerId), null);
    }

    /**
     * Gets the customer ID that was not found, if applicable.
     * 
     * @return the customer ID, or null if this exception was created for an email search
     */
    public String getCustomerId() {
        return switch (this) {
            case ById byId -> byId.customerId();
            case ByEmail ignored -> null;
            default -> throw new IllegalStateException("Unexpected value: " + this);
        };
    }

    /**
     * Gets the email that was not found, if applicable.
     * 
     * @return the email, or null if this exception was created for an ID search
     */
    public String getEmail() {
        return switch (this) {
            case ById ignored -> null;
            case ByEmail byEmail -> byEmail.email();
            default -> throw new IllegalStateException("Unexpected value: " + this);
        };
    }
}