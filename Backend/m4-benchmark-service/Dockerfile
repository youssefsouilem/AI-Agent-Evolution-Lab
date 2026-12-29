# M4 (Benchmark & Safety) : image Docker, meme methode que M5 (deux etapes).
# Etape 1 : Maven construit le .jar. Etape 2 : une image Java legere qui lance seulement le .jar.
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml .
COPY src ./src
RUN mvn -B -DskipTests package

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /build/target/m4-benchmark-service-0.1.0.jar app.jar
USER 10001
EXPOSE 8084
ENTRYPOINT ["java", "-jar", "app.jar"]
