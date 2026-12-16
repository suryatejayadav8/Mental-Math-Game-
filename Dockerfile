# ===================================================================
# Multi-stage Dockerfile for Mental Math Game Spring Boot REST API
# ===================================================================

# Stage 1: Build executable Spring Boot JAR with Maven & JDK 17
FROM maven:3.9.6-eclipse-temurin-17 AS builder
WORKDIR /app

# Cache dependencies
COPY pom.xml .
RUN mvn dependency:go-offline -B

# Compile source code and package bootable JAR
COPY src ./src
RUN mvn clean package -DskipTests -B

# Stage 2: Lightweight JRE 17 Alpine runtime
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

# Run as non-privileged service user for cloud security
RUN addgroup -S appgroup && adduser -S appuser -G appgroup
USER appuser

# Copy executable Spring Boot JAR from build stage
COPY --from=builder /app/target/*-boot.jar app.jar

# Dynamic port binding for cloud platforms (Render, Railway, etc.)
ENV PORT=8080
EXPOSE ${PORT}

# JVM tuning for container efficiency (fits comfortably within 512MB RAM limits)
ENTRYPOINT ["java", "-XX:+UseSerialGC", "-Xmx350m", "-Djava.security.egd=file:/dev/./urandom", "-jar", "app.jar"]
