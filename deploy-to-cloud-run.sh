#!/bin/bash

################################################################################
# Cloud Run Deployment Script for Service Demo Application
#
# This script:
# 1. Creates a dedicated service account for the Cloud Run service
# 2. Assigns appropriate IAM roles for Google Cloud Workload Identity authentication
# 3. Builds the container image using Cloud Build
# 4. Deploys the application to Cloud Run with proper identity configuration
#
# Usage:
#   ./deploy-to-cloud-run.sh [PROJECT_ID] [REGION]
#
# Example:
#   ./deploy-to-cloud-run.sh my-gcp-project us-central1
################################################################################

set -euo pipefail

# Color codes for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# Function to print colored output
log_info() {
    echo -e "${BLUE}[INFO]${NC} $1"
}

log_success() {
    echo -e "${GREEN}[SUCCESS]${NC} $1"
}

log_warning() {
    echo -e "${YELLOW}[WARNING]${NC} $1"
}

log_error() {
    echo -e "${RED}[ERROR]${NC} $1"
}

# Configuration variables
PROJECT_ID="${1:-}"
REGION="${2:-us-central1}"
SERVICE_NAME="service-demo"
SERVICE_ACCOUNT_NAME="service-demo-sa"
IMAGE_NAME="service-demo"
CUSTOMER_JOIN_BASE_URL="${CUSTOMER_JOIN_BASE_URL:-http://localhost:9090}"
WORKLOAD_IDENTITY_TARGET_AUDIENCE="${WORKLOAD_IDENTITY_TARGET_AUDIENCE:-}"

# Validate required parameters
if [ -z "$PROJECT_ID" ]; then
    log_error "PROJECT_ID is required"
    echo "Usage: $0 <PROJECT_ID> [REGION]"
    echo "Example: $0 my-gcp-project us-central1"
    exit 1
fi

log_info "Starting deployment for project: $PROJECT_ID"
log_info "Region: $REGION"
log_info "Service name: $SERVICE_NAME"

# Set the active project
log_info "Setting active GCP project..."
gcloud config set project "$PROJECT_ID"

# Enable required APIs
log_info "Enabling required GCP APIs..."
gcloud services enable \
    cloudbuild.googleapis.com \
    run.googleapis.com \
    artifactregistry.googleapis.com \
    iamcredentials.googleapis.com \
    --project="$PROJECT_ID"

log_success "APIs enabled successfully"

# Create service account if it doesn't exist
SERVICE_ACCOUNT_EMAIL="${SERVICE_ACCOUNT_NAME}@${PROJECT_ID}.iam.gserviceaccount.com"

log_info "Checking if service account exists: $SERVICE_ACCOUNT_EMAIL"
if gcloud iam service-accounts describe "$SERVICE_ACCOUNT_EMAIL" --project="$PROJECT_ID" &>/dev/null; then
    log_warning "Service account already exists: $SERVICE_ACCOUNT_EMAIL"
else
    log_info "Creating service account: $SERVICE_ACCOUNT_NAME"
    gcloud iam service-accounts create "$SERVICE_ACCOUNT_NAME" \
        --display-name="Service Demo Application Service Account" \
        --description="Service account for the service-demo Cloud Run service with Google Cloud Workload Identity authentication" \
        --project="$PROJECT_ID"

    log_success "Service account created: $SERVICE_ACCOUNT_EMAIL"
fi

# Assign IAM roles to the service account
log_info "Assigning IAM roles to service account..."

# Role 1: Service Account Token Creator (for Google Cloud Workload Identity token generation)
# This allows the service to generate identity tokens for itself
log_info "  - Adding serviceAccountTokenCreator role..."
gcloud projects add-iam-policy-binding "$PROJECT_ID" \
    --member="serviceAccount:${SERVICE_ACCOUNT_EMAIL}" \
    --role="roles/iam.serviceAccountTokenCreator" \
    --condition=None \
    --quiet

# Role 2: Cloud Run Invoker (to allow invocation if needed)
log_info "  - Adding run.invoker role..."
gcloud projects add-iam-policy-binding "$PROJECT_ID" \
    --member="serviceAccount:${SERVICE_ACCOUNT_EMAIL}" \
    --role="roles/run.invoker" \
    --condition=None \
    --quiet

# Role 3: Monitoring Metric Writer (for custom metrics)
log_info "  - Adding monitoring.metricWriter role..."
gcloud projects add-iam-policy-binding "$PROJECT_ID" \
    --member="serviceAccount:${SERVICE_ACCOUNT_EMAIL}" \
    --role="roles/monitoring.metricWriter" \
    --condition=None \
    --quiet

# Role 4: Cloud Trace Agent (for distributed tracing)
log_info "  - Adding cloudtrace.agent role..."
gcloud projects add-iam-policy-binding "$PROJECT_ID" \
    --member="serviceAccount:${SERVICE_ACCOUNT_EMAIL}" \
    --role="roles/cloudtrace.agent" \
    --condition=None \
    --quiet

log_success "IAM roles assigned successfully"

# Build the container image using Cloud Build
IMAGE_URL="gcr.io/${PROJECT_ID}/${IMAGE_NAME}"
log_info "Building container image: $IMAGE_URL"

gcloud builds submit \
    --tag "$IMAGE_URL" \
    --project="$PROJECT_ID" \
    --timeout=10m

log_success "Container image built successfully: $IMAGE_URL"

# Deploy to Cloud Run
log_info "Deploying to Cloud Run..."

# Build environment variables
ENV_VARS="SPRING_PROFILES_ACTIVE=prod,CUSTOMER_JOIN_BASE_URL=${CUSTOMER_JOIN_BASE_URL}"

# Only add WORKLOAD_IDENTITY_TARGET_AUDIENCE if explicitly provided
if [ -n "$WORKLOAD_IDENTITY_TARGET_AUDIENCE" ]; then
    log_info "Using Google Cloud Workload Identity target audience: $WORKLOAD_IDENTITY_TARGET_AUDIENCE"
    ENV_VARS="${ENV_VARS},WORKLOAD_IDENTITY_TARGET_AUDIENCE=${WORKLOAD_IDENTITY_TARGET_AUDIENCE}"
else
    log_info "No Google Cloud Workload Identity target audience specified, using application default"
fi

gcloud run deploy "$SERVICE_NAME" \
    --image="$IMAGE_URL" \
    --platform=managed \
    --region="$REGION" \
    --service-account="$SERVICE_ACCOUNT_EMAIL" \
    --allow-unauthenticated \
    --port=8080 \
    --memory=1Gi \
    --cpu=2 \
    --timeout=300 \
    --concurrency=80 \
    --min-instances=0 \
    --max-instances=10 \
    --set-env-vars="$ENV_VARS" \
    --project="$PROJECT_ID"

log_success "Service deployed successfully"

# Get the actual service URL
SERVICE_URL=$(gcloud run services describe "$SERVICE_NAME" \
    --platform=managed \
    --region="$REGION" \
    --project="$PROJECT_ID" \
    --format='value(status.url)')

log_info "Service URL: $SERVICE_URL"

# Display service information
echo ""
echo "=========================================="
log_success "Deployment completed successfully!"
echo "=========================================="
echo ""
echo "Service Details:"
echo "  Name:            $SERVICE_NAME"
echo "  URL:             $SERVICE_URL"
echo "  Region:          $REGION"
echo "  Service Account: $SERVICE_ACCOUNT_EMAIL"
echo "  Image:           $IMAGE_URL"
echo ""
echo "Service Identity (Google Cloud Workload Identity):"
echo "  The service runs with identity: $SERVICE_ACCOUNT_EMAIL"
echo "  JWT tokens retrieved from metadata service will contain this identity"
if [ -n "$WORKLOAD_IDENTITY_TARGET_AUDIENCE" ]; then
    echo "  Target audience: $WORKLOAD_IDENTITY_TARGET_AUDIENCE"
else
    echo "  Target audience: Using application default"
fi
echo ""
echo "API Endpoints:"
echo "  Health Check:    ${SERVICE_URL}/actuator/health"
echo "  Metrics:         ${SERVICE_URL}/actuator/metrics"
echo "  Prometheus:      ${SERVICE_URL}/actuator/prometheus"
echo "  Create Customer: POST ${SERVICE_URL}/api/customers"
echo "  List Customers:  GET ${SERVICE_URL}/api/customers"
echo ""
echo "Testing the deployment:"
echo "  curl ${SERVICE_URL}/actuator/health"
echo ""
echo "To view logs:"
echo "  gcloud run services logs read $SERVICE_NAME --region=$REGION --project=$PROJECT_ID"
echo ""
echo "To get Google Cloud Workload Identity token (from within the service):"
echo "  # Replace TARGET_AUDIENCE with the URL of the service you're calling"
echo "  curl -H 'Metadata-Flavor: Google' \\"
echo "    'http://metadata.google.internal/computeMetadata/v1/instance/service-accounts/default/identity?audience=TARGET_AUDIENCE'"
echo ""
echo "Environment Variables:"
echo "  CUSTOMER_JOIN_BASE_URL: $CUSTOMER_JOIN_BASE_URL"
if [ -n "$WORKLOAD_IDENTITY_TARGET_AUDIENCE" ]; then
    echo "  WORKLOAD_IDENTITY_TARGET_AUDIENCE: $WORKLOAD_IDENTITY_TARGET_AUDIENCE"
else
    echo "  WORKLOAD_IDENTITY_TARGET_AUDIENCE: (not set, using application default)"
fi
echo ""
