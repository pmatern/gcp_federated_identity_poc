package com.example.servicedemo;

import com.example.servicedemo.security.WorkloadIdentityTokenService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Profile;

/**
 * Main Spring Boot application class for the Customer Service Demo.
 *
 * <p>This application demonstrates a customer management service built with Spring Boot
 * and in-memory data storage. It provides REST APIs for customer CRUD operations,
 * metrics collection, and Google Cloud Workload Identity for service-to-service communication.</p>
 *
 * <p>Features:</p>
 * <ul>
 *   <li>Customer management with validation and in-memory persistence</li>
 *   <li>Integration with external customer join service</li>
 *   <li>Comprehensive metrics collection with Micrometer</li>
 *   <li>Google Cloud Workload Identity authentication for secure service communication</li>
 *   <li>Virtual thread support for improved performance</li>
 * </ul>
 *
 * @author Service Demo Team
 * @version 1.0
 * @since 1.0
 */
@SpringBootApplication
public class ServiceDemoApplication {

    private static final Logger logger = LoggerFactory.getLogger(ServiceDemoApplication.class);

    /**
     * Main entry point for the Spring Boot application.
     *
     * @param args command line arguments passed to the application
     */
    public static void main(String[] args) {
        SpringApplication.run(ServiceDemoApplication.class, args);
    }

    /**
     * Logs Google Cloud identity token upon application startup.
     *
     * <p>This bean is only active when the "prod" profile is enabled, allowing
     * integration tests and local development to run without requiring access
     * to the GCP metadata service.</p>
     *
     * @param tokenService the Workload Identity token service
     * @return CommandLineRunner that logs the identity token
     */
    @Bean
    @Profile("prod")
    public CommandLineRunner logIdentityTokenOnStartup(WorkloadIdentityTokenService tokenService) {
        return args -> {
            try {
                String token = tokenService.getIdentityToken();
                logger.info("Google Cloud identity token retrieved on startup: {}", token);
            } catch (WorkloadIdentityTokenService.IdentityTokenException e) {
                logger.warn("Failed to retrieve identity token on startup: {}", e.getMessage());
            }
        };
    }
}