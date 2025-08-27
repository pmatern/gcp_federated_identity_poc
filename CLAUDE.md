# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

This is a production-grade Spring Boot 3.3.5 application demonstrating Google Cloud Spanner integration with comprehensive observability features. It implements a Customer management REST API with full CRUD operations, using Spring Cloud GCP 5.6.1 for Spanner connectivity and Java 21 virtual threads for improved concurrency.

## Build and Development Commands

### Maven Operations
```bash
# Build the application
mvn clean compile

# Run tests
mvn test

# Package the application
mvn clean package

# Run the application locally
mvn spring-boot:run

# Run with specific profile
mvn spring-boot:run -Dspring-boot.run.profiles=prod
```

### Running the Application
```bash
# Start the application (from servicedemo directory)
cd servicedemo
mvn spring-boot:run

# The application will start on http://localhost:8080
# Health check: GET /actuator/health
# API endpoints: /api/customers/*
```

## Architecture Overview

The application follows a clean layered architecture:

### Package Structure (`com.example.servicedemo`)
- **model/**: Spanner entity classes with validation annotations (`Customer.java`)
- **repository/**: Data access layer extending `SpannerRepository` with custom queries
- **service/**: Business logic with metrics instrumentation and transaction management
- **controller/**: REST endpoints with comprehensive error handling and validation
- **config/**: Configuration classes for metrics, RestClient with JWT-SVID authentication, and Tomcat virtual threads
- **security/**: JWT-SVID service for GKE workload identity authentication
- **client/**: External service clients with automatic JWT authentication
- **exception/**: Global exception handling with structured error responses

### Key Components

**CustomerService**: 
- Business logic with `@Transactional` support
- Custom Micrometer metrics (customers.created, customers.updated, customers.deleted)
- Manual Timer.Sample instrumentation for performance monitoring
- UUID generation for customer IDs
- Integration with CustomerJoinClient for external service calls

**CustomerController**: 
- RESTful endpoints following REST conventions
- Input validation using Bean Validation (`@Valid`)
- Comprehensive error handling with appropriate HTTP status codes
- CORS enabled for cross-origin requests

**CustomerRepository**: 
- Extends `SpannerRepository<Customer, String>`
- Custom `@Query` annotations for complex queries
- Methods for email-based searches and customer counting

## Configuration Files

### application.yml
- **GCP Configuration**: Project ID, Spanner instance, and database settings via environment variables
- **Virtual Threads**: Enabled for improved concurrency (`spring.threads.virtual.enabled: true`)
- **Observability**: Actuator endpoints exposed (health, metrics, prometheus)
- **Logging**: Structured logging with trace/span IDs for distributed tracing

### Database Schema (schema.sql)
- `customers` table with UUID primary key
- Unique index on email field
- Index on last_name for efficient queries
- Spanner-specific features like commit timestamps

## API Endpoints

### Customer Management
- `POST /api/customers` - Create customer (validates required fields)
- `GET /api/customers/{id}` - Get customer by ID
- `GET /api/customers` - List all customers
- `PUT /api/customers/{id}` - Update customer
- `DELETE /api/customers/{id}` - Delete customer
- `GET /api/customers/search?email=` - Find by email
- `GET /api/customers/count` - Get total count

### Monitoring
- `GET /actuator/health` - Application health status
- `GET /actuator/metrics` - Application metrics
- `GET /actuator/prometheus` - Prometheus format metrics

## Environment Setup

### Required Environment Variables
```bash
export GCP_PROJECT_ID=your-project-id
export SPANNER_INSTANCE_ID=your-instance-id  
export SPANNER_DATABASE=your-database-name
export GOOGLE_APPLICATION_CREDENTIALS=path/to/service-account.json
export CUSTOMER_JOIN_BASE_URL=https://your-customerjoin-service
export JWT_SVID_TARGET_AUDIENCE=https://your-target-service
```

### Database Setup
Execute the DDL from `src/main/resources/schema.sql` in your Spanner database before running the application.

## Development Notes

### Virtual Threads Configuration
- Application uses Java 21 virtual threads via `TomcatConfig.java`
- Tomcat protocol handler configured with `newVirtualThreadPerTaskExecutor()`
- AsyncTaskExecutor bean configured for virtual thread usage

### JWT-SVID Authentication
- **JwtSvidService**: Retrieves JWT identity tokens from GKE metadata service
- **Token Caching**: 50-minute cache with thread-safe read/write locks for performance
- **Automatic Integration**: All RestClient instances automatically include JWT bearer tokens
- **GKE Metadata Endpoint**: `http://metadata.google.internal/computeMetadata/v1/instance/service-accounts/default/identity`
- **Configuration**: Target audience configurable via `jwt.svid.target-audience` property

### Metrics and Observability
- Custom business metrics registered with MeterRegistry
- HTTP request metrics with percentiles (0.5, 0.95, 0.99)
- Distributed tracing enabled with 100% sampling rate
- Actuator endpoints filter out `/actuator/*` from metrics

### Error Handling
- `GlobalExceptionHandler` provides consistent error responses
- Validation errors return detailed field-level error messages
- All exceptions logged appropriately without exposing sensitive information

### Testing Strategy
The application structure supports testing at multiple levels:
- Unit tests for service layer business logic
- Integration tests for repository layer with Spanner
- Web layer tests for controller endpoints

## Common Issues and Solutions

### Compilation Errors
- If AspectJ errors occur, ensure `spring-boot-starter-aop` dependency is present
- TimedAspect requires `@EnableAspectJAutoProxy` on main application class

### Runtime Issues
- Spanner connection failures: Verify GCP credentials and environment variables
- Virtual thread issues: Ensure Java 21 is being used
- Transaction manager errors: Check Spring Cloud GCP version compatibility with Spring Boot

### Version Compatibility
- Spring Boot 3.3.5 is compatible with Spring Cloud GCP 5.6.1
- Avoid upgrading Spring Boot to 3.4+ without checking Spring Cloud GCP compatibility
- Java 21 is required for virtual threads support

## Production Considerations

- Use `prod` profile for JSON structured logging
- Configure appropriate log retention via `logback-spring.xml`
- Monitor custom metrics: customers.created, customers.updated, customers.deleted
- Set up appropriate health checks and alerts on `/actuator/health`
- Consider connection pooling settings for high-load scenarios