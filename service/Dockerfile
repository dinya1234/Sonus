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

RUN groupadd --system sonus && useradd --system --gid sonus --home-dir /app sonus \
    && mkdir -p /app/uploads && chown -R sonus:sonus /app

ARG JAR_FILE=target/service-1.0-SNAPSHOT.jar
COPY --from=build --chown=sonus:sonus /workspace/${JAR_FILE} /app/app.jar

USER sonus
EXPOSE 8080 9090

# Render free даёт всего 512 МиБ на контейнер. Без жёстких лимитов JVM
# (heap + metaspace + code cache + стеки потоков) контейнер убивает по OOM.
# Значения подобраны так, чтобы пик старта укладывался примерно в 450 МиБ.
# Переопределить можно переменной JAVA_OPTS в Render.
ENV JAVA_OPTS="-XX:+UseSerialGC -Xms64m -Xmx192m -XX:MaxMetaspaceSize=144m -XX:ReservedCodeCacheSize=32m -XX:MaxDirectMemorySize=16m -Xss512k -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Djava.awt.headless=true -Dfile.encoding=UTF-8"

# Прод-профиль экономного режима: Swagger, Prometheus-экспорт и трейсинг
# не нужны на бесплатном инстансе, но заметно расходуют память и CPU.
ENV OPENAPI_ENABLED=false
ENV MANAGEMENT_PROMETHEUS_METRICS_EXPORT_ENABLED=false
ENV MANAGEMENT_TRACING_SAMPLING_PROBABILITY=0
ENV MANAGEMENT_OTLP_TRACING_EXPORT_ENABLED=false
ENV DB_POOL_SIZE=3
ENV SERVER_TOMCAT_THREADS_MAX=24
ENV SERVER_TOMCAT_THREADS_MIN_SPARE=4
ENV SERVER_TOMCAT_ACCEPT_COUNT=32
ENV SERVER_TOMCAT_MAX_CONNECTIONS=200

ENV SPRING_PROFILES_ACTIVE=""
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
