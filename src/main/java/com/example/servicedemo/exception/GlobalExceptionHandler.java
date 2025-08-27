package com.example.servicedemo.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Global exception handler for the Customer Service Demo application.
 * 
 * <p>This class provides centralized exception handling across all controllers
 * in the application. It handles both business logic exceptions and validation
 * errors, ensuring consistent error responses for clients.</p>
 * 
 * <p>Exception handling includes:</p>
 * <ul>
 *   <li>Customer-specific business exceptions</li>
 *   <li>Validation failures with detailed field-level errors</li>
 *   <li>Generic runtime and system exceptions</li>
 *   <li>Structured error responses with timestamps and request context</li>
 * </ul>
 * 
 * @author Service Demo Team
 * @version 1.0
 * @since 1.0
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger logger = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * Handles CustomerNotFoundException and returns a 404 Not Found response.
     * Uses modern pattern matching for enhanced type safety and context-aware logging.
     * 
     * @param ex the CustomerNotFoundException that was thrown
     * @param request the web request context
     * @return a structured error response with 404 status
     */
    @ExceptionHandler(CustomerNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleCustomerNotFoundException(
            CustomerNotFoundException ex, WebRequest request) {
        
        // Enhanced logging using pattern matching for better context
        var contextInfo = switch (ex) {
            case CustomerNotFoundException.ById byId -> 
                "Customer not found by ID: %s".formatted(byId.customerId());
            case CustomerNotFoundException.ByEmail byEmail -> 
                "Customer not found by email: %s".formatted(byEmail.email());
            default -> throw new IllegalStateException("Unexpected value: " + ex);
        };
        
        logger.warn("{}", contextInfo);
        return createErrorResponse(ex, HttpStatus.NOT_FOUND, "Customer Not Found", request);
    }

    /**
     * Handles CustomerAlreadyExistsException and returns a 409 Conflict response.
     * Uses modern pattern matching for enhanced type safety and context-aware logging.
     * 
     * @param ex the CustomerAlreadyExistsException that was thrown
     * @param request the web request context
     * @return a structured error response with 409 status
     */
    @ExceptionHandler(CustomerAlreadyExistsException.class)
    public ResponseEntity<ErrorResponse> handleCustomerAlreadyExistsException(
            CustomerAlreadyExistsException ex, WebRequest request) {
        
        // Enhanced logging using pattern matching for better context
        var contextInfo = switch (ex) {
            case CustomerAlreadyExistsException.ByEmail byEmail -> 
                "Customer already exists with email: %s".formatted(byEmail.email());
            case CustomerAlreadyExistsException.ByCustomerId byCustomerId -> 
                "Customer already exists with ID: %s".formatted(byCustomerId.customerId());
            case CustomerAlreadyExistsException.ByBoth byBoth -> 
                "Customer already exists with email: %s and ID: %s".formatted(byBoth.email(), byBoth.customerId());
            default -> throw new IllegalStateException("Unexpected value: " + ex);
        };
        
        logger.warn("{}", contextInfo);
        
        var errorResponse = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.CONFLICT.value(),
                "Customer Already Exists",
                ex.getMessage(),
                request.getDescription(false)
        );
        
        return new ResponseEntity<>(errorResponse, HttpStatus.CONFLICT);
    }

    /**
     * Handles IllegalArgumentException and returns a 400 Bad Request response.
     * 
     * @param ex the IllegalArgumentException that was thrown
     * @param request the web request context
     * @return a structured error response with 400 status
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleIllegalArgumentException(
            IllegalArgumentException ex, WebRequest request) {
        
        logger.error("IllegalArgumentException occurred: {}", ex.getMessage());
        
        final var errorResponse = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.BAD_REQUEST.value(),
                "Bad Request",
                ex.getMessage(),
                request.getDescription(false)
        );
        
        return new ResponseEntity<>(errorResponse, HttpStatus.BAD_REQUEST);
    }

    /**
     * Handles validation exceptions from @Valid annotations and returns a 400 Bad Request response.
     * 
     * @param ex the MethodArgumentNotValidException that was thrown
     * @param request the web request context
     * @return a structured validation error response with field-level errors
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ValidationErrorResponse> handleValidationExceptions(
            MethodArgumentNotValidException ex, WebRequest request) {
        
        logger.warn("Validation error occurred for request: {}", request.getDescription(false));
        
        // Use Stream API for cleaner error collection
        final var errors = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .collect(Collectors.toMap(
                    FieldError::getField,
                    error -> error.getDefaultMessage() != null ? error.getDefaultMessage() : "Invalid value",
                    (existing, replacement) -> existing // Keep first error if multiple for same field
                ));

        final var errorResponse = new ValidationErrorResponse(
                LocalDateTime.now(),
                HttpStatus.BAD_REQUEST.value(),
                "Validation Failed",
                "Input validation failed with %d error(s)".formatted(errors.size()),
                request.getDescription(false),
                errors
        );
        
        return new ResponseEntity<>(errorResponse, HttpStatus.BAD_REQUEST);
    }

    /**
     * Handles runtime exceptions and returns a 500 Internal Server Error response.
     * 
     * @param ex the RuntimeException that was thrown
     * @param request the web request context
     * @return a structured error response with 500 status
     */
    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<ErrorResponse> handleRuntimeException(
            RuntimeException ex, WebRequest request) {
        
        logger.error("Runtime exception occurred: {}", ex.getMessage(), ex);
        
        final var errorResponse = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.INTERNAL_SERVER_ERROR.value(),
                "Internal Server Error",
                "An unexpected error occurred. Please try again later.",
                request.getDescription(false)
        );
        
        return new ResponseEntity<>(errorResponse, HttpStatus.INTERNAL_SERVER_ERROR);
    }

    /**
     * Handles all other exceptions as a catch-all and returns a 500 Internal Server Error response.
     * 
     * @param ex the generic Exception that was thrown
     * @param request the web request context
     * @return a structured error response with 500 status
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGenericException(
            Exception ex, WebRequest request) {
        
        logger.error("Unexpected exception occurred: {} - {}", ex.getClass().getSimpleName(), ex.getMessage(), ex);
        
        final var errorResponse = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.INTERNAL_SERVER_ERROR.value(),
                "Internal Server Error",
                "An unexpected system error occurred. Please contact support if this persists.",
                request.getDescription(false)
        );
        
        return new ResponseEntity<>(errorResponse, HttpStatus.INTERNAL_SERVER_ERROR);
    }

    /**
     * Helper method to create a standardized error response.
     * 
     * @param ex the exception that was thrown
     * @param status the HTTP status for the response
     * @param error the error type description
     * @param request the web request context
     * @return a ResponseEntity with the structured error response
     */
    private ResponseEntity<ErrorResponse> createErrorResponse(
            Exception ex, HttpStatus status, String error, WebRequest request) {
        var errorResponse = new ErrorResponse(
                LocalDateTime.now(),
                status.value(),
                error,
                ex.getMessage(),
                request.getDescription(false)
        );
        return new ResponseEntity<>(errorResponse, status);
    }

    /**
     * Standard error response structure for API errors.
     * Provides consistent error information across all endpoints.
     */
    public record ErrorResponse(
        LocalDateTime timestamp,
        int status,
        String error,
        String message,
        String path
    ) {}

    /**
     * Extended error response for validation failures.
     * Includes field-level validation error details.
     */
    public record ValidationErrorResponse(
        LocalDateTime timestamp,
        int status,
        String error,
        String message,
        String path,
        Map<String, String> validationErrors
    ) {
        public ValidationErrorResponse {
            // Defensive copy of the validation errors map
            validationErrors = validationErrors != null ? Map.copyOf(validationErrors) : Map.of();
        }
    }
}