FROM gradle:9-jdk21 AS build
WORKDIR /src
COPY settings.gradle.kts build.gradle.kts ./
COPY src ./src
RUN gradle bootJar --no-daemon

FROM eclipse-temurin:21-jre
WORKDIR /srv
COPY --from=build /src/build/libs/*.jar app.jar
ENV PORT=8000 DATA_DIR=/data
EXPOSE 8000
RUN mkdir -p /data && chown 65534:65534 /data
USER 65534:65534
HEALTHCHECK CMD curl -fsS -o /dev/null "http://127.0.0.1:${PORT}/health" || exit 1
CMD ["java", "-jar", "app.jar"]
