# Spring Cloud GCP Service Demo Application

A production-grade Spring Boot application demonstrating integration with Google Cloud Spanner, complete with comprehensive logging, metrics, and observability features.

## Features

- **Spring Boot 3.3.5** with Java 21
- **Google Cloud Spanner** integration using Spring Cloud GCP 5.6.1
- **RESTful API** with full CRUD operations
- **Production-grade logging** with structured JSON logging
- **Metrics and monitoring** using Micrometer and Actuator
- **Distributed tracing** with Brave and Zipkin
- **Input validation** with Bean Validation
- **Global exception handling**
- **Transaction management**

## API Endpoints

### Customer Management
- `POST /api/customers` - Create a new customer
- `GET /api/customers/{id}` - Get customer by ID
- `GET /api/customers` - Get all customers
- `PUT /api/customers/{id}` - Update customer
- `DELETE /api/customers/{id}` - Delete customer
- `GET /api/customers/search?email={email}` - Find customer by email
- `GET /api/customers/count` - Get total customer count
- `GET /api/customers/health` - Health check

### Monitoring Endpoints
- `GET /actuator/health` - Application health
- `GET /actuator/metrics` - Application metrics
- `GET /actuator/prometheus` - Prometheus metrics
- `GET /actuator/info` - Application info

## Setup Instructions

### Prerequisites
- Java 21+
- Maven 3.8+
- Google Cloud Project with Spanner API enabled
- Google Cloud Spanner instance and database

### Configuration

1. **Set environment variables:**
   ```bash
   export GCP_PROJECT_ID=your-project-id
   export SPANNER_INSTANCE_ID=your-instance-id
   export SPANNER_DATABASE=your-database-name
   export GOOGLE_APPLICATION_CREDENTIALS=path/to/service-account.json
   ```

2. **Create Spanner database and tables:**
   Execute the DDL statements from `src/main/resources/schema.sql` in your Spanner database.

3. **Run the application:**
   ```bash
   cd servicedemo
   mvn spring-boot:run
   ```

### Database Schema

The application requires a `customers` table in your Spanner database:

```sql
CREATE TABLE customers (
  customer_id STRING(36) NOT NULL,
  first_name STRING(50) NOT NULL,
  last_name STRING(50) NOT NULL,
  email STRING(100) NOT NULL,
  phone_number STRING(20),
  created_at TIMESTAMP NOT NULL OPTIONS (allow_commit_timestamp=true),
  updated_at TIMESTAMP NOT NULL OPTIONS (allow_commit_timestamp=true)
) PRIMARY KEY (customer_id);
```

## Sample API Usage

### Create a Customer
```bash
curl -X POST http://localhost:8080/api/customers \
  -H "Content-Type: application/json" \
  -d '{
    "firstName": "John",
    "lastName": "Doe",
    "email": "john.doe@example.com",
    "phoneNumber": "+1-555-0123"
  }'
```

### Get All Customers
```bash
curl http://localhost:8080/api/customers
```

### Get Customer by ID
```bash
curl http://localhost:8080/api/customers/{customer-id}
```

## Observability Features

### Logging
- Structured JSON logging in production profile
- Console logging in development
- Configurable log levels
- Request tracing with trace and span IDs

### Metrics
- Custom business metrics (customers created/updated/deleted)
- HTTP request metrics with percentiles
- Database operation timing
- JVM metrics
- Prometheus endpoint for scraping

### Tracing
- Distributed tracing with trace and span IDs
- Integration with Brave and Zipkin
- Request flow tracking across services

### Health Checks
- Application health status
- Database connectivity checks
- Custom health indicators

## Configuration Profiles

- **Default/Development**: Console logging, debug information
- **Production**: JSON logging, file rotation, optimized for container deployment

## Production Deployment

### Environment Variables
```bash
GCP_PROJECT_ID=your-project-id
SPANNER_INSTANCE_ID=your-instance-id
SPANNER_DATABASE=your-database-name
GOOGLE_APPLICATION_CREDENTIALS=/path/to/service-account.json
SPRING_PROFILES_ACTIVE=prod
```

### Docker Deployment
Build and run using the included configuration:

```bash
cd servicedemo
mvn clean package
java -jar target/service-demo-0.0.1-SNAPSHOT.jar
```

## Security Considerations

- Uses Google Cloud IAM for authentication
- Input validation on all endpoints
- Proper error handling without information leakage
- No sensitive data in logs

## Monitoring and Alerting

The application exposes metrics that can be scraped by Prometheus and visualized in Grafana:

- Request latency and throughput
- Error rates
- Database query performance
- Custom business metrics
- JVM resource utilization