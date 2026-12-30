FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml .
COPY src ./src
# Le cache garde les bibliotheques Maven : apres la premiere fois, reconstruire M5 est rapide
RUN --mount=type=cache,target=/root/.m2 mvn -B -DskipTests package

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /build/target/m5-optimization-service-1.0.0.jar app.jar
USER 10001
EXPOSE 8085
ENTRYPOINT ["java", "-jar", "app.jar"]
