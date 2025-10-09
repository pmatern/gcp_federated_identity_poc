# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

This is a production-grade Spring Boot 3.3.5 application demonstrating a Customer management REST API with comprehensive observability features. It implements full CRUD operations using an in-memory data structure (ConcurrentHashMap) for thread-safe storage, and Java 21 virtual threads for improved concurrency.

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

### Deploying to Cloud Run
```bash
# Deploy to Google Cloud Run with automatic service account setup
./deploy-to-cloud-run.sh YOUR_PROJECT_ID us-central1

# The script will:
# - Create a dedicated service account (service-demo-sa)
# - Assign IAM roles for Google Cloud Workload Identity authentication
# - Build and deploy the container to Cloud Run
# - Configure Google Cloud Workload Identity with the service's identity

# See DEPLOYMENT.md for detailed deployment documentation
```

### Deploying to GKE
```bash
# Deploy to Google Kubernetes Engine with Workload Identity
./deploy-to-gke.sh YOUR_PROJECT_ID us-central1 service-demo-cluster

# The script will:
# - Create or verify GKE cluster with Workload Identity enabled
# - Create a dedicated service account (service-demo-sa)
# - Assign IAM roles for Google Cloud Workload Identity authentication
# - Build and deploy the container to GKE
# - Set up Workload Identity binding
# - Deploy as an internal VPC service (ClusterIP)

# See DEPLOYMENT_GKE.md for detailed GKE deployment documentation
```

## Architecture Overview

The application follows a clean layered architecture:

### Package Structure (`com.example.servicedemo`)
- **model/**: Entity classes with validation annotations (`Customer.java`)
- **repository/**: Data access layer using in-memory storage (ConcurrentHashMap) with custom queries
- **service/**: Business logic with metrics instrumentation
- **controller/**: REST endpoints with comprehensive error handling and validation
- **config/**: Configuration classes for metrics, RestClient with Google Cloud Workload Identity authentication, and Tomcat virtual threads
- **security/**: Google Cloud Workload Identity service for GKE workload identity authentication
- **client/**: External service clients with automatic JWT authentication
- **exception/**: Global exception handling with structured error responses

### Key Components

**CustomerService**:
- Business logic with comprehensive validation
- Custom Micrometer metrics (customers.created, customers.updated, customers.deleted)
- Manual Timer.Sample instrumentation for performance monitoring
- UUID generation for customer IDs
- Integration with CustomerJoinClient for external service calls

**CustomerController**:
- RESTful endpoints following REST conventions
- Input validation using Bean Validation (`@Valid`)
- Comprehensive error handling with appropriate HTTP status codes
- CORS enabled for cross-origin requests

**InMemoryCustomerRepository**:
- Thread-safe in-memory storage using `ConcurrentHashMap<String, Customer>`
- Implements `CustomerRepositoryInterface` with all CRUD operations
- Methods for email-based searches, pattern matching, and customer counting
- Stream-based query implementations for filtering and sorting

## Configuration Files

### application.yml
- **Virtual Threads**: Enabled for improved concurrency (`spring.threads.virtual.enabled: true`)
- **Observability**: Actuator endpoints exposed (health, metrics, prometheus)
- **Logging**: Structured logging with trace/span IDs for distributed tracing
- **External Services**: CustomerJoinClient base URL and Google Cloud Workload Identity configuration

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

### Optional Environment Variables
```bash
# Optional: Configure external CustomerJoinClient service
export CUSTOMER_JOIN_BASE_URL=https://your-customerjoin-service

# Optional: Configure Google Cloud Workload Identity authentication for GKE
export WORKLOAD_IDENTITY_TARGET_AUDIENCE=https://your-target-service
```

No database setup is required - the application uses in-memory storage that is automatically initialized on startup.

## Development Notes

### Virtual Threads Configuration
- Application uses Java 21 virtual threads via `TomcatConfig.java`
- Tomcat protocol handler configured with `newVirtualThreadPerTaskExecutor()`
- AsyncTaskExecutor bean configured for virtual thread usage

### Google Cloud Workload Identity Authentication
- **WorkloadIdentityTokenService**: Retrieves JWT identity tokens from GKE metadata service
- **Token Caching**: 50-minute cache with thread-safe read/write locks for performance
- **Automatic Integration**: All RestClient instances automatically include JWT bearer tokens
- **GKE Metadata Endpoint**: `http://metadata.google.internal/computeMetadata/v1/instance/service-accounts/default/identity`
- **Configuration**: Target audience configurable via `workload.identity.target-audience` property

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
- Integration tests for repository layer with in-memory storage
- Web layer tests for controller endpoints

### In-Memory Storage
- **Thread Safety**: ConcurrentHashMap ensures thread-safe operations
- **Data Persistence**: Data is stored in memory and will be lost on application restart
- **Performance**: Fast read/write operations with no network latency
- **Limitations**: Not suitable for production use where data persistence is required

## Common Issues and Solutions

### Compilation Errors
- If AspectJ errors occur, ensure `spring-boot-starter-aop` dependency is present
- TimedAspect requires `@EnableAspectJAutoProxy` on main application class

### Runtime Issues
- Virtual thread issues: Ensure Java 21 is being used
- Memory issues: In-memory storage can grow unbounded, monitor heap usage
- External service connectivity: Verify CustomerJoinClient base URL configuration

### Version Compatibility
- Java 21 is required for virtual threads support
- Spring Boot 3.3.5 used for latest features and stability

## Production Considerations

- Use `prod` profile for JSON structured logging
- Configure appropriate log retention via `logback-spring.xml`
- Monitor custom metrics: customers.created, customers.updated, customers.deleted
- Set up appropriate health checks and alerts on `/actuator/health`
- **Important**: In-memory storage is not suitable for production - data will be lost on restart
- Consider replacing InMemoryCustomerRepository with a persistent storage solution for production use
