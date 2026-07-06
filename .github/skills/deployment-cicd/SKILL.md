---
name: deployment-cicd
description: 'Builds multi-stage Dockerfiles (non-root, pinned base images, minimal layers), hardens Kubernetes manifests with liveness/readiness probes,
 resource limits, securityContext, and ConfigMap/Secret injection, and orchestrates GitHub Actions CI/CD pipelines with build → test → SAST → image push → deploy stages.
 Includes rollback and progressive delivery patterns.
 Use this skill when containerizing microservices, deploying to Kubernetes, configuring CI/CD pipelines, managing secrets, implementing health checks, or planning rollout strategies.
 Triggers: Docker build, Dockerfile, Kubernetes deployment, K8s manifest, GitOps, GitHub Actions, CI/CD pipeline, container security, health check, rollback, progressive delivery.'
---

# Deployment & CI/CD — Skill

## When to use / when NOT to use

**Use this skill when:**
- Building Docker images for Spring Boot 3 microservices.
- Deploying to Kubernetes (EKS, GKE, AKS, or self-managed).
- Setting up CI/CD pipelines in GitHub Actions.
- Configuring liveness and readiness probes.
- Managing secrets and configuration (ConfigMap, Secret).
- Planning rollout and rollback strategies.
- Implementing SAST (static analysis), dependency scanning, or image scanning.

**Do NOT use this skill for:**
- Implementation code — use `spring-boot-implementation`.
- Test strategy — use `test-automation`.
- Requirements or design — use earlier phases.

## Required inputs

Before you begin, have ready:
1. **Built application artifact** (JAR/WAR from `mvn clean package`).
2. **Service configuration** (database URL, secrets, feature flags).
3. **Kubernetes cluster details** (namespace, resource quotas, ingress controller).
4. **Container registry** (Docker Hub, ECR, GCR, private registry).
5. **Monitoring and logging setup** (what to observe post-deployment).

If any of these are missing, request them before proceeding.

## Step-by-step procedure

### 1. Build a production-grade Dockerfile

**Guidelines:**
- Use multi-stage build (smaller final image, reduced attack surface).
- Pinned base image versions (never `:latest`).
- Non-root user (security best practice).
- Minimal layers (reduce image size and complexity).
- Health check endpoint.

**Bad:**
```dockerfile
# ❌ Single stage, root user, :latest base image
FROM openjdk:17
WORKDIR /app
COPY target/OrderService-0.0.1-SNAPSHOT.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
```

**Good:**
```dockerfile
# Stage 1: Build (dependency resolution, compilation)
FROM maven:3.9.2-eclipse-temurin-17 AS builder
WORKDIR /build
COPY pom.xml .
# ✅ Cache layer: download dependencies first
RUN mvn dependency:go-offline
COPY src src
RUN mvn clean package -DskipTests

# Stage 2: Runtime (minimal image)
FROM eclipse-temurin:17.0.7_7-jre-alpine
WORKDIR /app

# ✅ Non-root user for security
RUN addgroup -S spring && adduser -S spring -G spring

# ✅ Copy only the built JAR from builder stage
COPY --from=builder /build/target/OrderService-0.0.1-SNAPSHOT.jar app.jar

# ✅ Expose port
EXPOSE 8080

# ✅ Health check
HEALTHCHECK --interval=30s --timeout=3s --start-period=40s --retries=3 \
  CMD curl -f http://localhost:8080/health || exit 1

# ✅ Switch to non-root user
USER spring

# ✅ Runtime arguments (configurable via K8s env vars)
ENTRYPOINT ["java", \
  "-server", \
  "-XX:+UseG1GC", \
  "-XX:MaxRAMPercentage=75.0", \
  "-XX:+ParallelRefProcEnabled", \
  "-XX:+UnlockDiagnosticVMOptions", \
  "-XX:G1NewCollectionHeuristicPercent=30", \
  "-XX:G1ReservePercent=10", \
  "-XX:InitiatingHeapOccupancyPercent=35", \
  "-XX:+HeapDumpOnOutOfMemoryError", \
  "-XX:HeapDumpPath=/tmp/heapdump.hprof", \
  "-jar", "app.jar"]
```

**Dockerfile template:**
See [templates/Dockerfile](./templates/Dockerfile).

### 2. Configure Kubernetes manifests with security and observability

**Guidelines:**
- Deployment: pod spec with resource requests/limits, security context.
- Service: expose internal port only (no NodePort for databases).
- Probes: liveness (restart on failure) and readiness (route traffic only when ready).
- ConfigMap: externalize configuration (not secrets).
- Secret: manage secrets (API keys, DB passwords) via secrets, not ConfigMap.
- RBAC: minimize permissions.
- Network Policy: restrict inbound/outbound traffic.

**Bad:**
```yaml
# ❌ No resource limits, no security context, no probes
apiVersion: apps/v1
kind: Deployment
metadata:
  name: order-service
spec:
  replicas: 1
  selector:
    matchLabels:
      app: order-service
  template:
    metadata:
      labels:
        app: order-service
    spec:
      containers:
      - name: order-service
        image: myregistry.azurecr.io/order-service:latest
        ports:
        - containerPort: 8080
        env:
        - name: DB_PASSWORD
          value: "secret123"  # ❌ Secrets in ConfigMap!
```

**Good:**
```yaml
# ✅ Production-ready Kubernetes manifest
apiVersion: v1
kind: ConfigMap
metadata:
  name: order-service-config
  namespace: ecomm
data:
  # Application config (non-sensitive)
  SPRING_PROFILES_ACTIVE: production
  SPRING_DATASOURCE_URL: "jdbc:mysql://mysql-service:3306/orders"
  SPRING_CACHE_TYPE: simple
  LOGGING_LEVEL_ROOT: INFO
  LOGGING_LEVEL_COM_EXAMPLE: DEBUG

---
apiVersion: v1
kind: Secret
metadata:
  name: order-service-secrets
  namespace: ecomm
type: Opaque
data:
  # Base64 encoded (created via: echo -n 'password' | base64)
  SPRING_DATASOURCE_PASSWORD: <base64-password>
  SPRING_DATASOURCE_USERNAME: <base64-username>
  SPRING_JPA_HIBERNATE_DDL_AUTO: <base64-validate>

---
apiVersion: apps/v1
kind: Deployment
metadata:
  name: order-service
  namespace: ecomm
  labels:
    app: order-service
    version: v1
spec:
  replicas: 3  # ✅ High availability
  selector:
    matchLabels:
      app: order-service
  strategy:
    type: RollingUpdate
    rollingUpdate:
      maxSurge: 1
      maxUnavailable: 0  # ✅ Zero-downtime deployments
  template:
    metadata:
      labels:
        app: order-service
        version: v1
      annotations:
        prometheus.io/scrape: "true"
        prometheus.io/port: "8080"
        prometheus.io/path: "/actuator/prometheus"
    spec:
      # ✅ Pod security context
      securityContext:
        fsGroup: 1000
        runAsNonRoot: true
        runAsUser: 1000
        seccompProfile:
          type: RuntimeDefault

      # ✅ Service account with minimal permissions
      serviceAccountName: order-service

      # ✅ Init container for database migrations (if needed)
      initContainers:
      - name: db-migrate
        image: myregistry.azurecr.io/order-service-migrations:v1.0.0
        env:
        - name: SPRING_DATASOURCE_URL
          valueFrom:
            configMapKeyRef:
              name: order-service-config
              key: SPRING_DATASOURCE_URL

      containers:
      - name: order-service
        image: myregistry.azurecr.io/order-service:v1.0.0  # ✅ Pinned version
        imagePullPolicy: IfNotPresent

        # ✅ Resource requests and limits
        resources:
          requests:
            memory: "512Mi"
            cpu: "250m"
          limits:
            memory: "1Gi"
            cpu: "1000m"

        # ✅ Ports
        ports:
        - name: http
          containerPort: 8080
          protocol: TCP

        # ✅ Environment variables from ConfigMap and Secret
        envFrom:
        - configMapRef:
            name: order-service-config
        - secretRef:
            name: order-service-secrets

        # ✅ Liveness probe (restart if unhealthy)
        livenessProbe:
          httpGet:
            path: /health
            port: http
            scheme: HTTP
          initialDelaySeconds: 40  # Give JVM time to start
          periodSeconds: 10
          timeoutSeconds: 3
          failureThreshold: 3

        # ✅ Readiness probe (route traffic only when ready)
        readinessProbe:
          httpGet:
            path: /ready
            port: http
            scheme: HTTP
          initialDelaySeconds: 20
          periodSeconds: 5
          timeoutSeconds: 2
          failureThreshold: 2

        # ✅ Container security context
        securityContext:
          allowPrivilegeEscalation: false
          capabilities:
            drop:
            - ALL
          readOnlyRootFilesystem: true
          runAsNonRoot: true
          runAsUser: 1000

        # ✅ Volume mounts for logs and temp
        volumeMounts:
        - name: tmp
          mountPath: /tmp
        - name: cache
          mountPath: /app/cache

      # ✅ Volumes (ephemeral, not persisted)
      volumes:
      - name: tmp
        emptyDir: {}
      - name: cache
        emptyDir: {}

      # ✅ Pod disruption budget (for safe evictions)
      affinity:
        podAntiAffinity:
          preferredDuringSchedulingIgnoredDuringExecution:
          - weight: 100
            podAffinityTerm:
              labelSelector:
                matchExpressions:
                - key: app
                  operator: In
                  values:
                  - order-service
              topologyKey: kubernetes.io/hostname

---
apiVersion: v1
kind: Service
metadata:
  name: order-service
  namespace: ecomm
  labels:
    app: order-service
spec:
  type: ClusterIP  # ✅ Internal service only
  selector:
    app: order-service
  ports:
  - name: http
    port: 8080
    targetPort: http
    protocol: TCP

---
apiVersion: policy/v1
kind: PodDisruptionBudget
metadata:
  name: order-service-pdb
  namespace: ecomm
spec:
  minAvailable: 2
  selector:
    matchLabels:
      app: order-service

---
apiVersion: rbac.authorization.k8s.io/v1
kind: ServiceAccount
metadata:
  name: order-service
  namespace: ecomm

---
apiVersion: autoscaling/v2
kind: HorizontalPodAutoscaler
metadata:
  name: order-service-hpa
  namespace: ecomm
spec:
  scaleTargetRef:
    apiVersion: apps/v1
    kind: Deployment
    name: order-service
  minReplicas: 3
  maxReplicas: 10
  metrics:
  - type: Resource
    resource:
      name: cpu
      target:
        type: Utilization
        averageUtilization: 70
  - type: Resource
    resource:
      name: memory
      target:
        type: Utilization
        averageUtilization: 80
  behavior:
    scaleDown:
      stabilizationWindowSeconds: 300
      policies:
      - type: Percent
        value: 50
        periodSeconds: 60
    scaleUp:
      stabilizationWindowSeconds: 0
      policies:
      - type: Percent
        value: 100
        periodSeconds: 30
```

**Kubernetes manifest template:**
See [templates/deployment.yaml](./templates/deployment.yaml).

### 3. Implement health checks (liveness and readiness)

**In Spring Boot (Java 17):**
```java
@RestController
@RequestMapping("/")
@Slf4j
public class HealthController {

    @Autowired
    private DataSource dataSource;

    /**
     * Liveness probe: Is the app running?
     * Restart pod if this returns 503.
     */
    @GetMapping("/health")
    public ResponseEntity<HealthStatus> liveness() {
        // ✅ Simple check: app is running, endpoints are responsive
        HealthStatus status = HealthStatus.builder()
            .status("UP")
            .timestamp(LocalDateTime.now())
            .build();

        return ResponseEntity.ok(status);
    }

    /**
     * Readiness probe: Is the app ready to accept traffic?
     * Only route traffic if this returns 200.
     */
    @GetMapping("/ready")
    public ResponseEntity<ReadinessStatus> readiness() {
        // ✅ Check critical dependencies
        try {
            // Check database connectivity
            Connection conn = dataSource.getConnection();
            conn.close();

            // Check cache (if applicable)
            // cacheManager.getCacheNames().isEmpty(); // Should have caches

            ReadinessStatus status = ReadinessStatus.builder()
                .status("READY")
                .database("UP")
                .cache("UP")
                .timestamp(LocalDateTime.now())
                .build();

            return ResponseEntity.ok(status);

        } catch (SQLException ex) {
            log.error("Database check failed: {}", ex.getMessage());

            ReadinessStatus status = ReadinessStatus.builder()
                .status("NOT_READY")
                .database("DOWN")
                .error(ex.getMessage())
                .timestamp(LocalDateTime.now())
                .build();

            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(status);
        }
    }
}

record HealthStatus(String status, LocalDateTime timestamp) {}

record ReadinessStatus(String status, String database, String cache,
                       String error, LocalDateTime timestamp) {}
```

### 4. Set up GitHub Actions CI/CD pipeline

**Guidelines:**
- Build: Compile, test, lint.
- SAST: SonarQube, Checkmarx, or GitHub CodeQL.
- Dependency scan: OWASP Dependency-Check or GitHub Dependabot.
- Image build & push: to container registry.
- Deploy: to Kubernetes (dev → staging → prod).
- Rollback: manual or automatic (canary, blue-green).

**GitHub Actions workflow:**
See [templates/ci-pipeline.yml](./templates/ci-pipeline.yml).

### 5. Configure secrets management

**Best practices:**
- Store secrets in GitHub Secrets (not in code or config files).
- Use K8s Secrets, not ConfigMap for sensitive data.
- Rotate secrets regularly.
- Audit secret access.

**In GitHub Actions:**
```yaml
env:
  REGISTRY: ghcr.io

jobs:
  build:
    runs-on: ubuntu-latest
    steps:
    - uses: actions/checkout@v3

    - name: Build and push image
      env:
        REGISTRY_TOKEN: ${{ secrets.REGISTRY_TOKEN }}
        REGISTRY_USER: ${{ secrets.REGISTRY_USER }}
      run: |
        docker build -t $REGISTRY/order-service:${{ github.sha }} .
        docker login -u $REGISTRY_USER -p $REGISTRY_TOKEN $REGISTRY
        docker push $REGISTRY/order-service:${{ github.sha }}
```

**In Kubernetes:**
```bash
# Create secret from command line (GitHub Actions or CI/CD)
kubectl create secret generic order-service-secrets \
  --from-literal=DB_PASSWORD=$DB_PASSWORD \
  --from-literal=DB_USERNAME=$DB_USERNAME \
  -n ecomm

# Or use Sealed Secrets / External Secrets Operator for GitOps
```

### 6. Plan rollout and rollback strategies

**Rolling update (default):**
```yaml
strategy:
  type: RollingUpdate
  rollingUpdate:
    maxSurge: 1          # Run 1 extra pod during update
    maxUnavailable: 0    # Zero downtime
```

**Canary deployment (advanced):**
- Deploy new version to 10% of traffic.
- Monitor metrics (error rate, latency).
- If healthy, gradually increase to 100%.
- If issues, rollback immediately.

**Blue-green deployment:**
- Deploy new version alongside old version.
- Switch traffic atomically.
- Easy rollback (switch back to blue).

**Rollback:**
```bash
# Automatic (if readiness probe fails)
kubectl get deployment order-service -n ecomm

# Manual rollback (if needed)
kubectl rollout undo deployment/order-service -n ecomm
kubectl rollout undo deployment/order-service -n ecomm --to-revision=2
```

## Production standards checklist

- [ ] **Dockerfile:** Multi-stage build, pinned base image, non-root user, health check.
- [ ] **Image size:** < 500MB (lean JRE + app).
- [ ] **K8s manifests:** Resource requests/limits, liveness/readiness probes, security context.
- [ ] **Secrets:** In K8s Secret, not ConfigMap; rotated regularly; audited.
- [ ] **RBAC:** Service account with minimal permissions.
- [ ] **Network policy:** Restrict inbound/outbound traffic.
- [ ] **Health endpoints:** `/health` (liveness) and `/ready` (readiness) implemented.
- [ ] **Observability:** Logs to stdout, metrics exported (Prometheus), correlation IDs.
- [ ] **CI/CD pipeline:** Build → Test → SAST → Image → Deploy → Verify.
- [ ] **Scanning:** SAST, dependency scan, image scan in pipeline.
- [ ] **Rollout strategy:** RollingUpdate with zero downtime, PDB, HPA.
- [ ] **Rollback plan:** Documented and tested.
- [ ] **Documentation:** Deployment runbook, troubleshooting guide.

## GOOD vs BAD examples

See [templates/Dockerfile](./templates/Dockerfile), [templates/deployment.yaml](./templates/deployment.yaml), and [templates/ci-pipeline.yml](./templates/ci-pipeline.yml) for complete examples.

## Definition of Done for this phase

Deployment is complete when:
1. ✅ Docker image builds successfully, scans pass (SAST, dependency, image).
2. ✅ Kubernetes manifests are valid (`kubectl apply --dry-run`).
3. ✅ Manifests include resource limits, probes, and security context.
4. ✅ Health endpoints (`/health`, `/ready`) are implemented and working.
5. ✅ Secrets are in K8s Secret, not hardcoded.
6. ✅ CI/CD pipeline is set up and all stages pass.
7. ✅ Application deployed and ready in dev/staging environment.
8. ✅ Monitoring and alerting configured.
9. ✅ Rollout and rollback plans documented and tested.
10. ✅ Production deployment approved and scheduled.

## Bundled resources

- **[templates/Dockerfile](./templates/Dockerfile)** — Multi-stage, production-ready Dockerfile.
- **[templates/deployment.yaml](./templates/deployment.yaml)** — Complete, hardened Kubernetes manifests with ConfigMap, Secret, Deployment, Service, HPA, PDB.
- **[templates/ci-pipeline.yml](./templates/ci-pipeline.yml)** — GitHub Actions CI/CD pipeline with build, test, SAST, image push, and deploy stages.

---

*Last updated: 2026-07-04*

