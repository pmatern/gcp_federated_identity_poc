package com.example.servicedemo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/**
 * Main Spring Boot application class for the Customer Service Demo.
 * 
 * <p>This application demonstrates a customer management service built with Spring Boot
 * and Google Cloud Spanner integration. It provides REST APIs for customer CRUD operations,
 * metrics collection, and JWT-SVID authentication for service-to-service communication.</p>
 * 
 * <p>Features:</p>
 * <ul>
 *   <li>Customer management with validation and persistence to Spanner</li>
 *   <li>Integration with external customer join service</li>
 *   <li>Comprehensive metrics collection with Micrometer</li>
 *   <li>JWT-SVID authentication for secure service communication</li>
 *   <li>Virtual thread support for improved performance</li>
 * </ul>
 * 
 * @author Service Demo Team
 * @version 1.0
 * @since 1.0
 */
@SpringBootApplication
@EnableTransactionManagement
public class ServiceDemoApplication {

    /**
     * Main entry point for the Spring Boot application.
     * 
     * @param args command line arguments passed to the application
     */
    public static void main(String[] args) {
        SpringApplication.run(ServiceDemoApplication.class, args);
    }
}