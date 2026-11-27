# ── Stage 1: Build ──────────────────────────────
FROM maven:3.9.6-eclipse-temurin-21 AS build
WORKDIR /app

# Copy pom.xml trước để cache dependencies
COPY pom.xml .
RUN mvn dependency:go-offline -B

# Copy source code và build
COPY src ./src
RUN mvn clean package -DskipTests -B

# ── Stage 2: Run ─────────────────────────────────
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# run as an unprivileged user
RUN addgroup -S app && adduser -S app -G app
USER app

# Copy JAR từ stage build
COPY --from=build /app/target/*.jar app.jar

# PORT: injected by PaaS hosts; docker-compose.prod.yml sets 8080
EXPOSE 8080

CMD ["sh", "-c", "exec java -Dserver.port=${PORT:-8080} -Dspring.profiles.active=prod -jar app.jar"]
