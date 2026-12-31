# syntax=docker/dockerfile:1

# Build stage. The cache mount keeps Gradle and the dependencies between builds.
FROM eclipse-temurin:21-jdk-noble AS build
WORKDIR /src
COPY gradlew settings.gradle.kts build.gradle.kts gradle.lockfile ./
COPY gradle gradle
COPY src src
RUN --mount=type=cache,target=/root/.gradle \
    ./gradlew --no-daemon --console=plain bootJar \
 && java -Djarmode=tools -jar build/libs/*.jar extract --destination /out \
 && mv /out/*.jar /out/app.jar

# Runtime stage. Megaminx pictures contain text, so the image needs fontconfig
# and a font. This one has both, and curl for the health check; Alpine and
# distroless images don't. CI draws a megaminx to make sure.
FROM eclipse-temurin:21-jre-noble
WORKDIR /app
COPY --from=build /out/lib lib
COPY --from=build /out/app.jar app.jar
USER 10001
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --start-interval=2s --retries=3 \
  CMD curl -fsS -o /dev/null http://localhost:8080/actuator/health
# Exiting on an OutOfMemoryError lets Docker's restart policy replace the JVM.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=50", "-XX:+ExitOnOutOfMemoryError", "-jar", "app.jar"]
