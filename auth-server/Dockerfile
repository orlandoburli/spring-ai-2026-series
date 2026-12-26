# Build stage: compile and package with Maven on JDK 25
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /workspace
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src src
RUN mvn -q -B package -DskipTests

# Runtime stage: JRE only
FROM eclipse-temurin:25-jre
WORKDIR /app
RUN useradd --system --uid 10001 app
COPY --from=build /workspace/target/procurement-auth-server-*.jar app.jar
USER app
EXPOSE 9000
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
