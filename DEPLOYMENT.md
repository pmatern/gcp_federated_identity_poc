# Cloud Run Deployment Guide

This guide explains how to deploy the Service Demo application to Google Cloud Run with proper Google Cloud Workload Identity authentication configuration.

## Overview

The deployment script (`deploy-to-cloud-run.sh`) automates the complete deployment process including:

1. **Service Account Creation**: Creates a dedicated service account for the Cloud Run service
2. **IAM Configuration**: Assigns appropriate roles for Google Cloud Workload Identity authentication and observability
3. **Container Build**: Builds the Docker image using Cloud Build
4. **Cloud Run Deployment**: Deploys the service with proper identity configuration

## Prerequisites

### Required Tools
- `gcloud` CLI installed and configured
- Authenticated to your GCP project (`gcloud auth login`)
- Appropriate permissions to create resources in the target project

### Required GCP Permissions
Your user account needs the following roles:
- `roles/iam.serviceAccountAdmin` - To create service accounts
- `roles/resourcemanager.projectIamAdmin` - To assign IAM roles
- `roles/run.admin` - To deploy Cloud Run services
- `roles/cloudbuild.builds.editor` - To build container images

## Quick Start

### 1. Set Your Project ID
```bash
export PROJECT_ID="your-gcp-project-id"
```

### 2. (Optional) Configure External Services
If your service needs to call external services:

```bash
# Base URL for CustomerJoinClient service
export CUSTOMER_JOIN_BASE_URL="https://your-customerjoin-service-url"

# Google Cloud Workload Identity target audience (URL of the service you're calling)
# This should be the URL of the service you want to authenticate to
export WORKLOAD_IDENTITY_TARGET_AUDIENCE="https://your-target-service-url"
```

**Important:** The `WORKLOAD_IDENTITY_TARGET_AUDIENCE` should be the URL of the **service you're calling** (the target), not your own service URL. If not set, the application will use the default from `application.yml`.

### 3. Run the Deployment Script
```bash
./deploy-to-cloud-run.sh $PROJECT_ID us-central1
```

The script takes two arguments:
- **PROJECT_ID** (required): Your GCP project ID
- **REGION** (optional): GCP region for deployment (default: `us-central1`)

## What the Script Does

### 1. API Enablement
Enables required Google Cloud APIs:
- Cloud Build API (`cloudbuild.googleapis.com`)
- Cloud Run API (`run.googleapis.com`)
- Artifact Registry API (`artifactregistry.googleapis.com`)
- IAM Credentials API (`iamcredentials.googleapis.com`)

### 2. Service Account Creation
Creates a service account: `service-demo-sa@{PROJECT_ID}.iam.gserviceaccount.com`

This service account represents the identity of your Cloud Run service and is used for:
- Runtime identity of the service
- Google Cloud Workload Identity token generation (the tokens will contain this identity)
- Authentication to other services

### 3. IAM Role Assignment

The script assigns the following IAM roles to the service account:

| Role | Purpose |
|------|---------|
| `roles/iam.serviceAccountTokenCreator` | Allows the service to generate identity tokens (Google Cloud Workload Identity) for itself |
| `roles/run.invoker` | Allows the service to invoke other Cloud Run services |
| `roles/monitoring.metricWriter` | Enables custom metrics export to Cloud Monitoring |
| `roles/cloudtrace.agent` | Enables distributed tracing export |

### 4. Container Image Build
Builds the Docker image using the multi-stage Dockerfile:
- **Stage 1**: Maven build (downloads dependencies, compiles code, packages JAR)
- **Stage 2**: Runtime image (JRE 21 with application JAR)
- Image is pushed to Google Container Registry: `gcr.io/{PROJECT_ID}/service-demo`

### 5. Cloud Run Deployment
Deploys the service with the following configuration:

| Setting | Value | Description |
|---------|-------|-------------|
| Platform | Managed | Fully managed Cloud Run |
| Service Account | `service-demo-sa` | Dedicated service account |
| Authentication | Unauthenticated | Allows public access (configure as needed) |
| Memory | 1Gi | Memory allocation |
| CPU | 2 | CPU allocation |
| Concurrency | 80 | Requests per container instance |
| Min Instances | 0 | Scale to zero when idle |
| Max Instances | 10 | Maximum scale |
| Port | 8080 | Application port |

### 6. Google Cloud Workload Identity Configuration
The script allows you to optionally configure the `WORKLOAD_IDENTITY_TARGET_AUDIENCE` environment variable. This should be set to the **URL of the service you want to call** (not your own service URL). If not provided, the application uses the default value from `application.yml`.

## Google Cloud Workload Identity Authentication

### How It Works

When your Cloud Run service needs to authenticate to another service:

1. **Token Retrieval**: The service calls the GCP metadata service:
   ```bash
   curl -H "Metadata-Flavor: Google" \
     "http://metadata.google.internal/computeMetadata/v1/instance/service-accounts/default/identity?audience=TARGET_AUDIENCE"
   ```

2. **Token Contents**: The JWT token contains:
   - **Issuer**: `https://accounts.google.com`
   - **Subject**: The service account email (`service-demo-sa@{PROJECT_ID}.iam.gserviceaccount.com`)
   - **Audience**: The URL of the service being called (TARGET_AUDIENCE parameter)
   - **Email**: The service account email (in the `email` claim)

   **Note:** The audience should always be set to the URL of the service you're calling, not your own service URL.

3. **Verification**: The receiving service verifies:
   - Token signature (using Google's public keys)
   - Token hasn't expired
   - Audience matches the expected value
   - Subject/email matches the expected service identity

### Using Google Cloud Workload Identity in Your Code

The application includes `WorkloadIdentityTokenService` which automatically:
- Retrieves JWT tokens from the metadata service
- Caches tokens for 50 minutes (they expire in 60 minutes)
- Injects tokens into RestClient calls via `RestClientConfig`

Example configuration in the service:
```java
// The WORKLOAD_IDENTITY_TARGET_AUDIENCE environment variable is automatically set
// by the deployment script to the service's own URL

// RestClient beans automatically include Workload Identity authentication
@Bean
public RestClient customerJoinClient(RestClient.Builder builder, WorkloadIdentityTokenService tokenService) {
    return builder
        .baseUrl(customerJoinBaseUrl)
        .requestInterceptor((request, body, execution) -> {
            String token = tokenService.getIdentityToken();
            request.getHeaders().setBearerAuth(token);
            return execution.execute(request, body);
        })
        .build();
}
```

## Post-Deployment

### Verify the Deployment

1. **Health Check**:
   ```bash
   SERVICE_URL=$(gcloud run services describe service-demo \
     --platform=managed \
     --region=us-central1 \
     --format='value(status.url)')

   curl $SERVICE_URL/actuator/health
   ```

2. **Test API Endpoints**:
   ```bash
   # Create a customer
   curl -X POST $SERVICE_URL/api/customers \
     -H "Content-Type: application/json" \
     -d '{
       "firstName": "John",
       "lastName": "Doe",
       "email": "john.doe@example.com",
       "phoneNumber": "555-1234"
     }'

   # List customers
   curl $SERVICE_URL/api/customers
   ```

3. **View Metrics**:
   ```bash
   curl $SERVICE_URL/actuator/metrics
   curl $SERVICE_URL/actuator/prometheus
   ```

### View Logs

```bash
gcloud run services logs read service-demo \
  --region=us-central1 \
  --project=$PROJECT_ID \
  --limit=50
```

### Test Google Cloud Workload Identity Token Retrieval

From within the Cloud Run service (e.g., via Cloud Shell with access):
```bash
curl -H "Metadata-Flavor: Google" \
  "http://metadata.google.internal/computeMetadata/v1/instance/service-accounts/default/identity?audience=${SERVICE_URL}"
```

This will return a JWT token that identifies the service as `service-demo-sa@{PROJECT_ID}.iam.gserviceaccount.com`.

## Security Considerations

### 1. Public Access
The deployment script configures the service with `--allow-unauthenticated`. For production:
- Remove public access: Use `--no-allow-unauthenticated`
- Configure IAM: Grant `roles/run.invoker` to specific users/services
- Use API Gateway or Load Balancer for fine-grained access control

### 2. Service Account Permissions
The service account has minimal permissions. Add additional roles only as needed:
```bash
gcloud projects add-iam-policy-binding $PROJECT_ID \
  --member="serviceAccount:service-demo-sa@${PROJECT_ID}.iam.gserviceaccount.com" \
  --role="roles/YOUR_REQUIRED_ROLE"
```

### 3. Secrets Management
For sensitive configuration:
- Use Secret Manager instead of environment variables
- Grant `roles/secretmanager.secretAccessor` to the service account
- Reference secrets in Cloud Run configuration

### 4. Network Security
For production deployments:
- Use VPC Connector for private network access
- Configure Serverless VPC Access
- Use Cloud Armor for DDoS protection

## Troubleshooting

### Build Failures
```bash
# Check Cloud Build logs
gcloud builds list --limit=5 --project=$PROJECT_ID

# View specific build logs
gcloud builds log BUILD_ID --project=$PROJECT_ID
```

### Deployment Failures
```bash
# Check service status
gcloud run services describe service-demo \
  --platform=managed \
  --region=us-central1 \
  --project=$PROJECT_ID

# View deployment logs
gcloud run services logs read service-demo \
  --region=us-central1 \
  --project=$PROJECT_ID
```

### Google Cloud Workload Identity Issues
- Verify the service account has `roles/iam.serviceAccountTokenCreator`
- Check that `WORKLOAD_IDENTITY_TARGET_AUDIENCE` environment variable is set correctly
- Ensure the metadata service is accessible (should be automatic in Cloud Run)
- Review application logs for JWT retrieval errors

## Clean Up

To delete all resources created by the deployment:

```bash
# Delete the Cloud Run service
gcloud run services delete service-demo \
  --platform=managed \
  --region=us-central1 \
  --project=$PROJECT_ID

# Delete the container image
gcloud container images delete gcr.io/$PROJECT_ID/service-demo \
  --project=$PROJECT_ID

# (Optional) Delete the service account
gcloud iam service-accounts delete service-demo-sa@${PROJECT_ID}.iam.gserviceaccount.com \
  --project=$PROJECT_ID
```

## Additional Resources

- [Cloud Run Documentation](https://cloud.google.com/run/docs)
- [Service Account Authentication](https://cloud.google.com/run/docs/securing/service-identity)
- [Google Cloud Workload Identity in GCP](https://cloud.google.com/compute/docs/instances/verifying-instance-identity)
- [Cloud Run Security Best Practices](https://cloud.google.com/run/docs/securing/security-overview)
