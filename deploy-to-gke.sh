#!/bin/bash

################################################################################
# GKE Deployment Script for Service Demo Application
#
# This script:
# 1. Creates or verifies GKE cluster with Workload Identity enabled
# 2. Creates a dedicated GCP service account for the application
# 3. Assigns appropriate IAM roles for Google Cloud Workload Identity authentication
# 4. Builds the container image using Cloud Build
# 5. Sets up Kubernetes namespace and service accounts
# 6. Configures Workload Identity binding
# 7. Creates firewall rule for Internal Load Balancer health checks
# 8. Deploys the application to GKE with Internal Load Balancer (ILB)
#
# The service is exposed via an Internal Load Balancer, making it accessible
# from any resource within the VPC (not just the cluster).
#
# Usage:
#   ./deploy-to-gke.sh [PROJECT_ID] [REGION] [CLUSTER_NAME]
#
# Example:
#   ./deploy-to-gke.sh my-gcp-project us-central1 service-demo-cluster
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
CLUSTER_NAME="${3:-service-demo-cluster}"
SERVICE_NAME="service-demo"
NAMESPACE="service-demo"
GCP_SERVICE_ACCOUNT_NAME="service-demo-sa"
K8S_SERVICE_ACCOUNT_NAME="service-demo-ksa"
IMAGE_NAME="service-demo"
CUSTOMER_JOIN_BASE_URL="${CUSTOMER_JOIN_BASE_URL:-http://localhost:9090}"
WORKLOAD_IDENTITY_TARGET_AUDIENCE="${WORKLOAD_IDENTITY_TARGET_AUDIENCE:-}"

# Validate required parameters
if [ -z "$PROJECT_ID" ]; then
    log_error "PROJECT_ID is required"
    echo "Usage: $0 <PROJECT_ID> [REGION] [CLUSTER_NAME]"
    echo "Example: $0 my-gcp-project us-central1 service-demo-cluster"
    exit 1
fi

log_info "Starting GKE deployment for project: $PROJECT_ID"
log_info "Region: $REGION"
log_info "Cluster: $CLUSTER_NAME"
log_info "Service name: $SERVICE_NAME"
log_info "Namespace: $NAMESPACE"

# Set the active project
log_info "Setting active GCP project..."
gcloud config set project "$PROJECT_ID"

# Enable required APIs
log_info "Enabling required GCP APIs..."
gcloud services enable \
    cloudbuild.googleapis.com \
    container.googleapis.com \
    compute.googleapis.com \
    artifactregistry.googleapis.com \
    iamcredentials.googleapis.com \
    --project="$PROJECT_ID"

log_success "APIs enabled successfully"

# Check if cluster exists, create if it doesn't
log_info "Checking if GKE cluster exists: $CLUSTER_NAME"
if gcloud container clusters describe "$CLUSTER_NAME" --region="$REGION" --project="$PROJECT_ID" &>/dev/null; then
    log_warning "GKE cluster already exists: $CLUSTER_NAME"
    log_info "Verifying Workload Identity is enabled..."

    # Get cluster to verify workload identity
    WORKLOAD_POOL=$(gcloud container clusters describe "$CLUSTER_NAME" \
        --region="$REGION" \
        --project="$PROJECT_ID" \
        --format="value(workloadIdentityConfig.workloadPool)")

    if [ -z "$WORKLOAD_POOL" ]; then
        log_error "Cluster exists but Workload Identity is not enabled"
        log_error "Please enable Workload Identity on the cluster or delete and recreate it"
        exit 1
    fi

    log_success "Workload Identity is enabled: $WORKLOAD_POOL"
else
    log_info "Creating GKE cluster with Workload Identity: $CLUSTER_NAME"
    gcloud container clusters create "$CLUSTER_NAME" \
        --region="$REGION" \
        --project="$PROJECT_ID" \
        --enable-ip-alias \
        --enable-autorepair \
        --enable-autoupgrade \
        --workload-pool="${PROJECT_ID}.svc.id.goog" \
        --num-nodes=1 \
        --machine-type=e2-medium \
        --disk-size=30 \
        --disk-type=pd-standard \
        --no-enable-basic-auth \
        --no-issue-client-certificate \
        --enable-stackdriver-kubernetes \
        --metadata disable-legacy-endpoints=true \
        --scopes=gke-default \
        --addons=HorizontalPodAutoscaling,HttpLoadBalancing,GcePersistentDiskCsiDriver

    log_success "GKE cluster created: $CLUSTER_NAME"
fi

# Create firewall rule for ILB health checks
log_info "Creating firewall rule for Internal Load Balancer health checks..."
if gcloud compute firewall-rules describe allow-ilb-health-checks --project="$PROJECT_ID" &>/dev/null; then
    log_warning "Firewall rule already exists: allow-ilb-health-checks"
else
    gcloud compute firewall-rules create allow-ilb-health-checks \
        --network=default \
        --action=allow \
        --direction=ingress \
        --source-ranges=35.191.0.0/16,130.211.0.0/22 \
        --rules=tcp:8080 \
        --project="$PROJECT_ID"

    log_success "Firewall rule created: allow-ilb-health-checks"
fi

# Get cluster credentials
log_info "Getting cluster credentials..."
gcloud container clusters get-credentials "$CLUSTER_NAME" \
    --region="$REGION" \
    --project="$PROJECT_ID"

log_success "Cluster credentials configured"

# Create GCP service account if it doesn't exist
GCP_SERVICE_ACCOUNT_EMAIL="${GCP_SERVICE_ACCOUNT_NAME}@${PROJECT_ID}.iam.gserviceaccount.com"

log_info "Checking if GCP service account exists: $GCP_SERVICE_ACCOUNT_EMAIL"
if gcloud iam service-accounts describe "$GCP_SERVICE_ACCOUNT_EMAIL" --project="$PROJECT_ID" &>/dev/null; then
    log_warning "GCP service account already exists: $GCP_SERVICE_ACCOUNT_EMAIL"
else
    log_info "Creating GCP service account: $GCP_SERVICE_ACCOUNT_NAME"
    gcloud iam service-accounts create "$GCP_SERVICE_ACCOUNT_NAME" \
        --display-name="Service Demo Application Service Account" \
        --description="Service account for the service-demo GKE workload with Google Cloud Workload Identity authentication" \
        --project="$PROJECT_ID"

    log_success "GCP service account created: $GCP_SERVICE_ACCOUNT_EMAIL"
fi

# Assign IAM roles to the GCP service account
log_info "Assigning IAM roles to GCP service account..."

# Role 1: Service Account Token Creator (for Google Cloud Workload Identity token generation)
log_info "  - Adding serviceAccountTokenCreator role..."
gcloud projects add-iam-policy-binding "$PROJECT_ID" \
    --member="serviceAccount:${GCP_SERVICE_ACCOUNT_EMAIL}" \
    --role="roles/iam.serviceAccountTokenCreator" \
    --condition=None \
    --quiet

# Role 2: Cloud Run Invoker (to allow invocation of Cloud Run services if needed)
log_info "  - Adding run.invoker role..."
gcloud projects add-iam-policy-binding "$PROJECT_ID" \
    --member="serviceAccount:${GCP_SERVICE_ACCOUNT_EMAIL}" \
    --role="roles/run.invoker" \
    --condition=None \
    --quiet

# Role 3: Monitoring Metric Writer (for custom metrics)
log_info "  - Adding monitoring.metricWriter role..."
gcloud projects add-iam-policy-binding "$PROJECT_ID" \
    --member="serviceAccount:${GCP_SERVICE_ACCOUNT_EMAIL}" \
    --role="roles/monitoring.metricWriter" \
    --condition=None \
    --quiet

# Role 4: Cloud Trace Agent (for distributed tracing)
log_info "  - Adding cloudtrace.agent role..."
gcloud projects add-iam-policy-binding "$PROJECT_ID" \
    --member="serviceAccount:${GCP_SERVICE_ACCOUNT_EMAIL}" \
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

# Update Kubernetes manifests with actual values
log_info "Updating Kubernetes manifests with project-specific values..."

# Create temp directory for processed manifests
TEMP_DIR=$(mktemp -d)
trap "rm -rf $TEMP_DIR" EXIT

# Process each manifest file
for manifest in k8s/*.yaml; do
    sed -e "s|PROJECT_ID|${PROJECT_ID}|g" \
        -e "s|gcr.io/PROJECT_ID/service-demo:latest|${IMAGE_URL}:latest|g" \
        "$manifest" > "$TEMP_DIR/$(basename $manifest)"
done

# Update deployment with environment variables
if [ -f "$TEMP_DIR/deployment.yaml" ]; then
    # Update CUSTOMER_JOIN_BASE_URL
    sed -i.bak "s|value: \"http://localhost:9090\"|value: \"${CUSTOMER_JOIN_BASE_URL}\"|g" "$TEMP_DIR/deployment.yaml"

    # Update WORKLOAD_IDENTITY_TARGET_AUDIENCE if provided
    if [ -n "$WORKLOAD_IDENTITY_TARGET_AUDIENCE" ]; then
        sed -i.bak "s|value: \"\"|value: \"${WORKLOAD_IDENTITY_TARGET_AUDIENCE}\"|g" "$TEMP_DIR/deployment.yaml"
    fi

    # Remove backup files
    rm -f "$TEMP_DIR/deployment.yaml.bak"
fi

log_success "Kubernetes manifests updated"

# Apply Kubernetes manifests
log_info "Applying Kubernetes manifests..."

# Create namespace
log_info "  - Creating namespace: $NAMESPACE"
kubectl apply -f "$TEMP_DIR/namespace.yaml"

# Create Kubernetes service account
log_info "  - Creating Kubernetes service account: $K8S_SERVICE_ACCOUNT_NAME"
kubectl apply -f "$TEMP_DIR/serviceaccount.yaml"

# Set up Workload Identity binding
log_info "Setting up Workload Identity binding..."
gcloud iam service-accounts add-iam-policy-binding "$GCP_SERVICE_ACCOUNT_EMAIL" \
    --role="roles/iam.workloadIdentityUser" \
    --member="serviceAccount:${PROJECT_ID}.svc.id.goog[${NAMESPACE}/${K8S_SERVICE_ACCOUNT_NAME}]" \
    --project="$PROJECT_ID"

log_success "Workload Identity binding configured"

# Apply service and deployment
log_info "  - Creating Kubernetes service..."
kubectl apply -f "$TEMP_DIR/service.yaml"

log_info "  - Creating deployment..."
kubectl apply -f "$TEMP_DIR/deployment.yaml"

log_success "Kubernetes manifests applied successfully"

# Wait for deployment to be ready
log_info "Waiting for deployment to be ready..."
kubectl wait --for=condition=available --timeout=300s \
    deployment/$SERVICE_NAME \
    -n $NAMESPACE

log_success "Deployment is ready"

# Get service information
log_info "Waiting for Internal Load Balancer IP to be assigned..."
for i in {1..30}; do
    ILB_IP=$(kubectl get service $SERVICE_NAME -n $NAMESPACE -o jsonpath='{.status.loadBalancer.ingress[0].ip}' 2>/dev/null || echo "")
    if [ -n "$ILB_IP" ]; then
        break
    fi
    log_info "  Waiting for ILB IP (attempt $i/30)..."
    sleep 10
done

if [ -z "$ILB_IP" ]; then
    log_error "Failed to retrieve Internal Load Balancer IP after 5 minutes"
    log_warning "You can check the status with: kubectl get service $SERVICE_NAME -n $NAMESPACE"
    ILB_IP="<pending>"
fi

SERVICE_PORT=$(kubectl get service $SERVICE_NAME -n $NAMESPACE -o jsonpath='{.spec.ports[0].port}')

# Display service information
echo ""
echo "=========================================="
log_success "Deployment completed successfully!"
echo "=========================================="
echo ""
echo "GKE Cluster Details:"
echo "  Cluster:         $CLUSTER_NAME"
echo "  Region:          $REGION"
echo "  Project:         $PROJECT_ID"
echo ""
echo "Service Details:"
echo "  Name:            $SERVICE_NAME"
echo "  Namespace:       $NAMESPACE"
echo "  Service Type:    Internal Load Balancer"
echo "  Internal IP:     $ILB_IP"
echo "  Port:            $SERVICE_PORT"
echo "  Service URL:     http://${ILB_IP}:${SERVICE_PORT}"
echo ""
echo "Identity Configuration:"
echo "  GCP Service Account:        $GCP_SERVICE_ACCOUNT_EMAIL"
echo "  K8s Service Account:        $K8S_SERVICE_ACCOUNT_NAME"
echo "  Workload Identity:          Enabled"
echo "  Workload Identity:          $GCP_SERVICE_ACCOUNT_EMAIL"
if [ -n "$WORKLOAD_IDENTITY_TARGET_AUDIENCE" ]; then
    echo "  Target Audience:            $WORKLOAD_IDENTITY_TARGET_AUDIENCE"
else
    echo "  Target Audience:            Using application default"
fi
echo ""
echo "API Endpoints (accessible from VPC):"
echo "  Health Check:    http://${ILB_IP}:${SERVICE_PORT}/actuator/health"
echo "  Metrics:         http://${ILB_IP}:${SERVICE_PORT}/actuator/metrics"
echo "  Prometheus:      http://${ILB_IP}:${SERVICE_PORT}/actuator/prometheus"
echo "  Create Customer: POST http://${ILB_IP}:${SERVICE_PORT}/api/customers"
echo "  List Customers:  GET http://${ILB_IP}:${SERVICE_PORT}/api/customers"
echo ""
echo "Testing the deployment (from any VM in the VPC):"
echo "  # The Internal Load Balancer is accessible from any resource in the VPC"
echo "  curl http://${ILB_IP}:${SERVICE_PORT}/actuator/health"
echo ""
echo "Testing from a pod in the cluster:"
echo "  kubectl run -it --rm test-pod --image=curlimages/curl:latest --restart=Never -n $NAMESPACE -- sh"
echo "  # Inside the pod:"
echo "  curl http://${ILB_IP}:${SERVICE_PORT}/actuator/health"
echo ""
echo "To view logs:"
echo "  kubectl logs -f deployment/$SERVICE_NAME -n $NAMESPACE"
echo ""
echo "To view pods:"
echo "  kubectl get pods -n $NAMESPACE"
echo ""
echo "To view service:"
echo "  kubectl get service $SERVICE_NAME -n $NAMESPACE"
echo ""
echo "To get a shell in a pod:"
echo "  kubectl exec -it deployment/$SERVICE_NAME -n $NAMESPACE -- sh"
echo ""
echo "Environment Variables:"
echo "  CUSTOMER_JOIN_BASE_URL: $CUSTOMER_JOIN_BASE_URL"
if [ -n "$WORKLOAD_IDENTITY_TARGET_AUDIENCE" ]; then
    echo "  WORKLOAD_IDENTITY_TARGET_AUDIENCE: $WORKLOAD_IDENTITY_TARGET_AUDIENCE"
else
    echo "  WORKLOAD_IDENTITY_TARGET_AUDIENCE: (not set, using application default)"
fi
echo ""
