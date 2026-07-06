# Multi-stage Dockerfile for Spring Boot 3 + Java 17
# Production-grade: non-root user, pinned base image, minimal layers, health check

# Stage 1: Builder (resolve dependencies, compile)
FROM maven:3.9.2-eclipse-temurin-17-alpine AS builder

WORKDIR /build

# ✅ Cache layer 1: Copy POM first (changes less frequently)
COPY pom.xml .
RUN mvn dependency:go-offline -B

# ✅ Cache layer 2: Copy source and build
COPY src src
RUN mvn clean package -DskipTests -B -q

# Stage 2: Runtime (minimal production image)
FROM eclipse-temurin:17.0.7_7-jre-alpine

# ✅ Metadata
LABEL maintainer="Platform Team <platform@example.com>"
LABEL description="Order Service microservice for e-commerce platform"
LABEL version="1.0.0"

WORKDIR /app

# ✅ Create non-root user for security
RUN addgroup -S appgroup && \
    adduser -S appuser -G appgroup

# ✅ Create temp and cache directories with correct permissions
RUN mkdir -p /app/cache /tmp/app && \
    chown -R appuser:appgroup /app /tmp/app

# ✅ Copy built JAR from builder stage (only what's needed)
COPY --from=builder --chown=appuser:appgroup /build/target/OrderService-0.0.1-SNAPSHOT.jar app.jar

# ✅ Expose port
EXPOSE 8080

# ✅ Health check (Kubernetes will use /health and /ready endpoints)
HEALTHCHECK --interval=30s --timeout=3s --start-period=40s --retries=3 \
  CMD wget -q -O - http://localhost:8080/health || exit 1

# ✅ Switch to non-root user (security best practice)
USER appuser

# ✅ JVM options for production
# - server: use server JIT compiler
# - G1GC: generational garbage collector (good for large heaps)
# - MaxRAMPercentage: use 75% of container memory limit
# - HeapDump: save heap dump on OOM (for debugging)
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
  "-XX:HeapDumpPath=/tmp/app/heapdump.hprof", \
  "-Dcom.sun.management.jmxremote=false", \
  "-Dfile.encoding=UTF-8", \
  "-Duser.timezone=UTC", \
  "-jar", "app.jar"]

# Environment variables (overridden by Kubernetes)
# These are defaults; actual values come from ConfigMap/Secret
ENV SPRING_PROFILES_ACTIVE=production \
    SPRING_DATASOURCE_URL=jdbc:mysql://mysql-service:3306/orders \
    JAVA_TOOL_OPTIONS="-XX:+UseStringDeduplication"

