# syntax=docker/dockerfile:1

# --- Сборка ---
FROM maven:3.9.11-eclipse-temurin-21 AS build
WORKDIR /workspace

COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN chmod +x mvnw && ./mvnw -q -DskipTests dependency:go-offline

COPY src src
RUN ./mvnw -q -DskipTests package

# --- Рабочий образ ---
FROM eclipse-temurin:21-jre-jammy
WORKDIR /app

RUN groupadd --system gng && useradd --system --gid gng --home-dir /app gng \
    && mkdir -p /app/uploads && chown -R gng:gng /app

ARG JAR_FILE=target/GNG-service-1.0-SNAPSHOT.jar
COPY --from=build --chown=gng:gng /workspace/${JAR_FILE} /app/app.jar

USER gng
EXPOSE 8080 9090

ENV JAVA_OPTS=""
ENV SPRING_PROFILES_ACTIVE=""
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
