package com.example.servicedemo.exception;

/**
 * Exception thrown when attempting to create a customer that already exists.
 * 
 * <p>This exception is thrown when a customer creation operation fails due to
 * a duplicate constraint violation, typically when trying to create a customer
 * with an email address that already exists in the system.</p>
 * 
 * <p>This class now uses sealed classes with record-based variants for better
 * type safety and pattern matching capabilities.</p>
 * 
 * @author Service Demo Team
 * @version 2.0
 * @since 1.0
 */
public sealed class CustomerAlreadyExistsException extends RuntimeException
    permits CustomerAlreadyExistsException.ByEmail, CustomerAlreadyExistsException.ByCustomerId, CustomerAlreadyExistsException.ByBoth {

    /**
     * Constructs a new CustomerAlreadyExistsException with the given message and cause.
     * 
     * @param message the error message
     * @param cause the underlying cause (can be null)
     */
    protected CustomerAlreadyExistsException(String message, Throwable cause) {
        super(message, cause);
    }

    /**
     * Creates a CustomerAlreadyExistsException for a duplicate email.
     * 
     * @param email the email address that already exists
     * @return a new CustomerAlreadyExistsException instance
     */
    public static CustomerAlreadyExistsException byEmail(String email) {
        return new ByEmail(email);
    }

    /**
     * Creates a CustomerAlreadyExistsException for a duplicate customer ID.
     * 
     * @param customerId the customer ID that already exists
     * @return a new CustomerAlreadyExistsException instance
     */
    public static CustomerAlreadyExistsException byCustomerId(String customerId) {
        return new ByCustomerId(customerId);
    }

    /**
     * Creates a CustomerAlreadyExistsException for duplicate email and customer ID.
     * 
     * @param email the email address that already exists
     * @param customerId the customer ID that already exists
     * @return a new CustomerAlreadyExistsException instance
     */
    public static CustomerAlreadyExistsException byBoth(String email, String customerId) {
        return new ByBoth(email, customerId);
    }

    /**
     * Exception variant for customer already exists by email.
     * 
     * @param email the email that already exists
     * @param message the error message
     * @param cause the underlying cause (can be null)
     */
    public static final class ByEmail extends CustomerAlreadyExistsException {
        private final String email;

        public ByEmail(String email) {
            this(email, "Customer with email '%s' already exists".formatted(email), null);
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
     * Exception variant for customer already exists by customer ID.
     * 
     * @param customerId the customer ID that already exists
     * @param message the error message
     * @param cause the underlying cause (can be null)
     */
    public static final class ByCustomerId extends CustomerAlreadyExistsException {
        private final String customerId;

        public ByCustomerId(String customerId) {
            this(customerId, "Customer with ID '%s' already exists".formatted(customerId), null);
        }

        public ByCustomerId(String customerId, String message, Throwable cause) {
            super(message, cause);
            this.customerId = customerId;
        }

        public String customerId() {
            return customerId;
        }
    }

    /**
     * Exception variant for customer already exists by both email and customer ID.
     * 
     * @param email the email that already exists
     * @param customerId the customer ID that already exists
     * @param message the error message
     * @param cause the underlying cause (can be null)
     */
    public static final class ByBoth extends CustomerAlreadyExistsException {
        private final String email;
        private final String customerId;

        public ByBoth(String email, String customerId) {
            this(email, customerId, 
                "Customer with email '%s' and ID '%s' already exists".formatted(email, customerId), null);
        }

        public ByBoth(String email, String customerId, String message, Throwable cause) {
            super(message, cause);
            this.email = email;
            this.customerId = customerId;
        }

        public String email() {
            return email;
        }

        public String customerId() {
            return customerId;
        }
    }

    /**
     * Convenience constructor for backwards compatibility.
     * 
     * @param email the email address that already exists
     * @deprecated Use {@link #byEmail(String)} instead
     */
    @Deprecated(since = "2.0", forRemoval = true)
    public CustomerAlreadyExistsException(String email) {
        this("Customer with email '%s' already exists".formatted(email), null);
    }

    /**
     * Gets the email that already exists, if applicable.
     * 
     * @return the duplicate email address, or null if not applicable
     */
    public String getEmail() {
        return switch (this) {
            case ByEmail byEmail -> byEmail.email();
            case ByCustomerId ignored -> null;
            case ByBoth byBoth -> byBoth.email();
            default -> throw new IllegalStateException("Unexpected value: " + this);
        };
    }

    /**
     * Gets the customer ID that already exists, if applicable.
     * 
     * @return the duplicate customer ID, or null if not applicable
     */
    public String getCustomerId() {
        return switch (this) {
            case ByEmail ignored -> null;
            case ByCustomerId byCustomerId -> byCustomerId.customerId();
            case ByBoth byBoth -> byBoth.customerId();
            default -> throw new IllegalStateException("Unexpected value: " + this);
        };
    }
}