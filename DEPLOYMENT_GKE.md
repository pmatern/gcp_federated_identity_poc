# GKE Deployment Guide

This guide explains how to deploy the Service Demo application to Google Kubernetes Engine (GKE) with proper Google Cloud Workload Identity authentication using Workload Identity.

## Overview

The deployment script (`deploy-to-gke.sh`) automates the complete GKE deployment process including:

1. **GKE Cluster Creation**: Creates or verifies a GKE cluster with Workload Identity enabled
2. **Service Account Creation**: Creates a dedicated GCP service account for the application
3. **IAM Configuration**: Assigns appropriate roles for Google Cloud Workload Identity authentication and observability
4. **Container Build**: Builds the Docker image using Cloud Build
5. **Kubernetes Resources**: Creates namespace, service accounts, deployment, and service
6. **Workload Identity Binding**: Binds the GCP service account to the Kubernetes service account
7. **GKE Deployment**: Deploys the service with internal VPC access (ClusterIP)

## Prerequisites

### Required Tools
- `gcloud` CLI installed and configured
- `kubectl` installed and configured
- Authenticated to your GCP project (`gcloud auth login`)
- Appropriate permissions to create resources in the target project

### Required GCP Permissions
Your user account needs the following roles:
- `roles/container.admin` - To create and manage GKE clusters
- `roles/iam.serviceAccountAdmin` - To create service accounts
- `roles/resourcemanager.projectIamAdmin` - To assign IAM roles
- `roles/cloudbuild.builds.editor` - To build container images
- `roles/compute.networkAdmin` - For VPC and network configuration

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

**Important:** The `WORKLOAD_IDENTITY_TARGET_AUDIENCE` should be the URL of the **service you're calling** (the target), not your own service URL.

### 3. Run the Deployment Script
```bash
./deploy-to-gke.sh $PROJECT_ID us-central1 service-demo-cluster
```

The script takes three arguments:
- **PROJECT_ID** (required): Your GCP project ID
- **REGION** (optional): GCP region for cluster (default: `us-central1`)
- **CLUSTER_NAME** (optional): GKE cluster name (default: `service-demo-cluster`)

## What the Script Does

### 1. API Enablement
Enables required Google Cloud APIs:
- Container API (`container.googleapis.com`)
- Compute Engine API (`compute.googleapis.com`)
- Cloud Build API (`cloudbuild.googleapis.com`)
- Artifact Registry API (`artifactregistry.googleapis.com`)
- IAM Credentials API (`iamcredentials.googleapis.com`)

### 2. GKE Cluster Creation
Creates a GKE cluster (if it doesn't exist) with the following configuration:

| Setting | Value | Description |
|---------|-------|-------------|
| Workload Identity | Enabled | Required for Google Cloud Workload Identity authentication |
| IP Alias | Enabled | VPC-native cluster |
| Auto-repair | Enabled | Automatic node repairs |
| Auto-upgrade | Enabled | Automatic node upgrades |
| Node Count | 1 per zone | Initial node count |
| Machine Type | e2-medium | 2 vCPU, 4GB RAM |
| Disk Size | 30GB | Boot disk size |
| Addons | HPA, HTTP LB, CSI | Horizontal Pod Autoscaling, Load Balancing, CSI driver |

**Important:** If the cluster already exists, the script verifies that Workload Identity is enabled. If not, you'll need to enable it manually or recreate the cluster.

### 3. Service Account Creation
Creates a GCP service account: `service-demo-sa@{PROJECT_ID}.iam.gserviceaccount.com`

This service account represents the identity of your application and is used for:
- Runtime identity of the pods
- Google Cloud Workload Identity token generation (the tokens will contain this identity)
- Authentication to other services

### 4. IAM Role Assignment

The script assigns the following IAM roles to the GCP service account:

| Role | Purpose |
|------|---------|
| `roles/iam.serviceAccountTokenCreator` | Allows the service to generate identity tokens (Google Cloud Workload Identity) for itself |
| `roles/run.invoker` | Allows the service to invoke Cloud Run services |
| `roles/monitoring.metricWriter` | Enables custom metrics export to Cloud Monitoring |
| `roles/cloudtrace.agent` | Enables distributed tracing export |

### 5. Container Image Build
Builds the Docker image using the multi-stage Dockerfile:
- **Stage 1**: Maven build (downloads dependencies, compiles code, packages JAR)
- **Stage 2**: Runtime image (JRE 21 with application JAR)
- Image is pushed to Google Container Registry: `gcr.io/{PROJECT_ID}/service-demo`

### 6. Kubernetes Resources Creation

The script creates the following Kubernetes resources:

#### Namespace
```yaml
apiVersion: v1
kind: Namespace
metadata:
  name: service-demo
```

#### Kubernetes Service Account
```yaml
apiVersion: v1
kind: ServiceAccount
metadata:
  name: service-demo-ksa
  namespace: service-demo
  annotations:
    iam.gke.io/gcp-service-account: service-demo-sa@PROJECT_ID.iam.gserviceaccount.com
```

#### Service (ClusterIP - Internal VPC Only)
```yaml
apiVersion: v1
kind: Service
metadata:
  name: service-demo
  namespace: service-demo
spec:
  type: ClusterIP  # Internal only - not exposed externally
  selector:
    app: service-demo
  ports:
  - name: http
    port: 80
    targetPort: 8080
```

#### Deployment
```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: service-demo
  namespace: service-demo
spec:
  replicas: 2
  selector:
    matchLabels:
      app: service-demo
  template:
    spec:
      serviceAccountName: service-demo-ksa
      containers:
      - name: service-demo
        image: gcr.io/PROJECT_ID/service-demo:latest
        ports:
        - containerPort: 8080
        resources:
          requests:
            memory: "512Mi"
            cpu: "500m"
          limits:
            memory: "1Gi"
            cpu: "1000m"
        livenessProbe:
          httpGet:
            path: /actuator/health/liveness
            port: 8080
        readinessProbe:
          httpGet:
            path: /actuator/health/readiness
            port: 8080
        startupProbe:
          httpGet:
            path: /actuator/health
            port: 8080
```

### 7. Workload Identity Binding
Binds the GCP service account to the Kubernetes service account:
```bash
gcloud iam service-accounts add-iam-policy-binding service-demo-sa@{PROJECT_ID}.iam.gserviceaccount.com \
  --role="roles/iam.workloadIdentityUser" \
  --member="serviceAccount:{PROJECT_ID}.svc.id.goog[service-demo/service-demo-ksa]"
```

This allows pods using the Kubernetes service account `service-demo-ksa` to act as the GCP service account `service-demo-sa`.

## Google Cloud Workload Identity Authentication with Workload Identity

### How It Works

When your GKE pod needs to authenticate to another service:

1. **Workload Identity**: The pod runs with the Kubernetes service account `service-demo-ksa`, which is bound to the GCP service account `service-demo-sa@{PROJECT_ID}.iam.gserviceaccount.com`

2. **Token Retrieval**: The service calls the GKE metadata service:
   ```bash
   curl -H "Metadata-Flavor: Google" \
     "http://metadata.google.internal/computeMetadata/v1/instance/service-accounts/default/identity?audience=TARGET_AUDIENCE"
   ```

3. **Token Contents**: The JWT token contains:
   - **Issuer**: `https://accounts.google.com`
   - **Subject**: The GCP service account email (`service-demo-sa@{PROJECT_ID}.iam.gserviceaccount.com`)
   - **Audience**: The URL of the service being called (TARGET_AUDIENCE parameter)
   - **Email**: The service account email (in the `email` claim)

   **Note:** The audience should always be set to the URL of the service you're calling, not your own service URL.

4. **Verification**: The receiving service verifies:
   - Token signature (using Google's public keys)
   - Token hasn't expired
   - Audience matches the expected value
   - Subject/email matches the expected service identity

### Using Google Cloud Workload Identity in Your Code

The application includes `WorkloadIdentityTokenService` which automatically:
- Retrieves JWT tokens from the metadata service
- Caches tokens for 50 minutes (they expire in 60 minutes)
- Injects tokens into RestClient calls via `RestClientConfig`

The Google Cloud Workload Identity configuration is the same for both Cloud Run and GKE when using Workload Identity.

## Post-Deployment

### Verify the Deployment

1. **Check Pod Status**:
   ```bash
   kubectl get pods -n service-demo
   ```

2. **Check Service**:
   ```bash
   kubectl get service service-demo -n service-demo
   ```

3. **View Logs**:
   ```bash
   kubectl logs -f deployment/service-demo -n service-demo
   ```

### Test API Endpoints (From Within the Cluster)

The service is only accessible from within the VPC via ClusterIP. To test:

```bash
# Create a test pod
kubectl run -it --rm test-pod --image=curlimages/curl:latest --restart=Never -n service-demo -- sh

# Inside the pod, test the service:
# Get the service IP from the output or use DNS name
curl http://service-demo.service-demo.svc.cluster.local/actuator/health

# Create a customer
curl -X POST http://service-demo.service-demo.svc.cluster.local/api/customers \
  -H "Content-Type: application/json" \
  -d '{
    "firstName": "John",
    "lastName": "Doe",
    "email": "john.doe@example.com",
    "phoneNumber": "555-1234"
  }'

# List customers
curl http://service-demo.service-demo.svc.cluster.local/api/customers
```

### Access from Other Services in the VPC

Other services running in the same GKE cluster can access the service using:
- **DNS Name**: `http://service-demo.service-demo.svc.cluster.local`
- **Short DNS Name**: `http://service-demo.service-demo` (from same namespace)
- **Cluster IP**: Use the ClusterIP shown in the deployment output

### View Metrics

From within a pod:
```bash
curl http://service-demo.service-demo.svc.cluster.local/actuator/metrics
curl http://service-demo.service-demo.svc.cluster.local/actuator/prometheus
```

### Test Google Cloud Workload Identity Token Retrieval

From within a pod (using the Kubernetes service account):
```bash
# Get a shell in the application pod
kubectl exec -it deployment/service-demo -n service-demo -- sh

# Inside the pod, retrieve a JWT token
curl -H "Metadata-Flavor: Google" \
  "http://metadata.google.internal/computeMetadata/v1/instance/service-accounts/default/identity?audience=https://your-target-service"
```

This will return a JWT token that identifies the service as `service-demo-sa@{PROJECT_ID}.iam.gserviceaccount.com`.

## Updating the Deployment

### Update Application Code
After making code changes:

1. Rebuild and push the image:
   ```bash
   gcloud builds submit --tag gcr.io/$PROJECT_ID/service-demo --project=$PROJECT_ID
   ```

2. Restart the deployment to pull the new image:
   ```bash
   kubectl rollout restart deployment/service-demo -n service-demo
   ```

3. Watch the rollout:
   ```bash
   kubectl rollout status deployment/service-demo -n service-demo
   ```

### Update Environment Variables

Edit the deployment:
```bash
kubectl edit deployment service-demo -n service-demo
```

Or update the `k8s/deployment.yaml` file and reapply:
```bash
kubectl apply -f k8s/deployment.yaml
```

### Scale the Deployment

```bash
# Scale to 3 replicas
kubectl scale deployment/service-demo --replicas=3 -n service-demo

# Enable horizontal pod autoscaling
kubectl autoscale deployment/service-demo --min=2 --max=10 --cpu-percent=80 -n service-demo
```

## Security Considerations

### 1. Internal VPC Access Only
The service uses `ClusterIP` type, which means:
- It's only accessible from within the Kubernetes cluster
- External traffic cannot reach it directly
- To expose externally, you would need to add an Ingress or LoadBalancer

### 2. Service Account Permissions
The GCP service account has minimal permissions. Add additional roles only as needed:
```bash
gcloud projects add-iam-policy-binding $PROJECT_ID \
  --member="serviceAccount:service-demo-sa@${PROJECT_ID}.iam.gserviceaccount.com" \
  --role="roles/YOUR_REQUIRED_ROLE"
```

### 3. Workload Identity Best Practices
- Each application should have its own GCP service account
- Use namespace isolation to separate workloads
- Regularly audit IAM bindings for Workload Identity users

### 4. Network Security
For enhanced security:
- Use Network Policies to restrict pod-to-pod communication
- Enable Binary Authorization for image signing
- Use Private GKE cluster for node isolation
- Configure VPC firewall rules

### 5. Secrets Management
For sensitive configuration:
- Use Kubernetes Secrets or Secret Manager
- Mount secrets as volumes or environment variables
- Grant `roles/secretmanager.secretAccessor` if using Secret Manager

## Troubleshooting

### Pod Startup Failures
```bash
# Check pod status
kubectl get pods -n service-demo

# Describe pod to see events
kubectl describe pod <pod-name> -n service-demo

# View pod logs
kubectl logs <pod-name> -n service-demo
```

### Workload Identity Issues
```bash
# Verify the annotation on K8s service account
kubectl get serviceaccount service-demo-ksa -n service-demo -o yaml

# Check IAM binding
gcloud iam service-accounts get-iam-policy service-demo-sa@${PROJECT_ID}.iam.gserviceaccount.com

# Test from within a pod
kubectl exec -it deployment/service-demo -n service-demo -- sh
curl -H "Metadata-Flavor: Google" \
  "http://metadata.google.internal/computeMetadata/v1/instance/service-accounts/default/email"
```

### Google Cloud Workload Identity Issues
- Verify the GCP service account has `roles/iam.serviceAccountTokenCreator`
- Check that `WORKLOAD_IDENTITY_TARGET_AUDIENCE` environment variable is set correctly
- Ensure Workload Identity binding is configured
- Review application logs for JWT retrieval errors

### Build Failures
```bash
# Check Cloud Build logs
gcloud builds list --limit=5 --project=$PROJECT_ID

# View specific build logs
gcloud builds log BUILD_ID --project=$PROJECT_ID
```

### Deployment Not Ready
```bash
# Check deployment status
kubectl describe deployment service-demo -n service-demo

# Check replica set
kubectl get replicaset -n service-demo

# Check events
kubectl get events -n service-demo --sort-by='.lastTimestamp'
```

## Clean Up

To delete all resources created by the deployment:

```bash
# Delete Kubernetes resources
kubectl delete namespace service-demo

# Delete the container image
gcloud container images delete gcr.io/$PROJECT_ID/service-demo \
  --project=$PROJECT_ID

# (Optional) Delete the GCP service account
gcloud iam service-accounts delete service-demo-sa@${PROJECT_ID}.iam.gserviceaccount.com \
  --project=$PROJECT_ID

# (Optional) Delete the GKE cluster
gcloud container clusters delete service-demo-cluster \
  --region=us-central1 \
  --project=$PROJECT_ID
```

## Comparison: GKE vs Cloud Run

| Feature | GKE (This Deployment) | Cloud Run |
|---------|----------------------|-----------|
| **Access** | Internal VPC only (ClusterIP) | Can be public or private |
| **Scaling** | Manual or HPA | Automatic (0 to N) |
| **Infrastructure** | Managed nodes | Serverless |
| **Cost** | Pay for nodes (running or not) | Pay per request |
| **Control** | Full Kubernetes control | Limited configuration |
| **Identity** | Workload Identity | Service Account (direct) |
| **Networking** | Full VPC integration | Serverless VPC connector |
| **Use Case** | Internal services, microservices | Public APIs, event-driven |

## Additional Resources

- [GKE Documentation](https://cloud.google.com/kubernetes-engine/docs)
- [Workload Identity](https://cloud.google.com/kubernetes-engine/docs/how-to/workload-identity)
- [Google Cloud Workload Identity in GCP](https://cloud.google.com/compute/docs/instances/verifying-instance-identity)
- [GKE Security Best Practices](https://cloud.google.com/kubernetes-engine/docs/how-to/hardening-your-cluster)
- [Kubernetes Services](https://kubernetes.io/docs/concepts/services-networking/service/)
