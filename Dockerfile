FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
COPY src src
RUN mvn -B -q package -DskipTests

FROM eclipse-temurin:21-jre
COPY --from=build /app/target/agent-orchestrator-*.jar /app.jar
ENTRYPOINT ["java", "--enable-preview", "-jar", "/app.jar"]
