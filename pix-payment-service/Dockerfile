# syntax=docker/dockerfile:1.7

FROM maven:3.9-eclipse-temurin-21-alpine AS builder
WORKDIR /workspace
COPY pix-payment-service/pom.xml ./pom.xml
COPY pix-payment-service/src ./src
RUN --mount=type=cache,target=/root/.m2 mvn -B clean package -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S appgroup && adduser -S appuser -G appgroup
COPY --from=builder /workspace/target/quarkus-app/lib/ /app/lib/
COPY --from=builder /workspace/target/quarkus-app/*.jar /app/
COPY --from=builder /workspace/target/quarkus-app/app/ /app/app/
COPY --from=builder /workspace/target/quarkus-app/quarkus/ /app/quarkus/
USER appuser
EXPOSE 8081
HEALTHCHECK --interval=30s --timeout=5s --start-period=20s --retries=3 \
  CMD wget --no-verbose --tries=1 --spider http://localhost:8081/q/health/live || exit 1
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-Dquarkus.http.host=0.0.0.0", "-jar", "/app/quarkus-run.jar"]
