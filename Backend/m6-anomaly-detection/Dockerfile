FROM maven:3.9-eclipse-temurin-17 AS build

WORKDIR /workspace
COPY pom.xml ./
COPY src ./src
RUN mvn -B -DskipTests package

FROM eclipse-temurin:17-jre-jammy

WORKDIR /app
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --system --gid 10001 app \
    && useradd --system --uid 10001 --gid app --home-dir /app app \
    && mkdir -p /app/data \
    && chown 10001:10001 /app/data

COPY --from=build --chown=10001:10001 /workspace/target/AnomalyDetection-0.0.1-SNAPSHOT.jar /app/app.jar

USER 10001:10001
EXPOSE 8086
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
