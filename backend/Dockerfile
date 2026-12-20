# syntax=docker/dockerfile:1

FROM eclipse-temurin:25-jdk-alpine AS build

WORKDIR /app

COPY .mvn/ .mvn
COPY mvnw pom.xml ./
RUN chmod +x ./mvnw
RUN --mount=type=cache,target=/root/.m2 ./mvnw dependency:go-offline -B

COPY src ./src

FROM build AS test
RUN --mount=type=cache,target=/root/.m2 ./mvnw test

FROM build AS package
RUN --mount=type=cache,target=/root/.m2 ./mvnw clean package -DskipTests

FROM eclipse-temurin:25-jre-alpine AS production

WORKDIR /app

COPY --from=package /app/target/vaops-backend.jar vaops-backend.jar

EXPOSE 8080

HEALTHCHECK --interval=10s --timeout=5s --start-period=30s --retries=5 \
  CMD wget -q -O /dev/null http://127.0.0.1:8080/hello || exit 1

ENTRYPOINT ["java", "-jar", "vaops-backend.jar"]
