# ==============================================================================
# Stage 1: Build con Maven Wrapper sobre JDK 17
# ==============================================================================
FROM eclipse-temurin:17-jdk-alpine AS builder

WORKDIR /build

COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw dependency:go-offline -B

COPY src/ src/
RUN ./mvnw clean package -DskipTests -B

# ==============================================================================
# Stage 2: Runtime liviano JRE 17 con usuario no-root
# ==============================================================================
FROM eclipse-temurin:17-jre-alpine AS runtime

RUN apk add --no-cache curl \
    && addgroup -S veridoc \
    && adduser -S veridoc -G veridoc

WORKDIR /app

COPY --from=builder /build/target/*.jar /app/app.jar
RUN chown -R veridoc:veridoc /app

USER veridoc

EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=40s --retries=3 \
  CMD curl -fsS http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/app.jar"]
