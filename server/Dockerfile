# Server image for Render. Build from the repo root: docker build -f server/Dockerfile .
# JDK 17 matches CI and local builds; the project declares no JVM toolchain.
FROM eclipse-temurin:17-jdk AS build
WORKDIR /app
COPY . .
# Leaves out :composeApp and the Android targets of :contracts and :shared (see settings.gradle.kts),
# so no Android SDK is needed.
ENV SERVER_ONLY=true
# gradle.properties asks for an 8 GB Gradle heap for the full KMP build; the server alone needs far
# less, and a build machine may not have 8 GB. The Kotlin compiler runs inside the Gradle JVM.
RUN ./gradlew :server:buildFatJar --no-daemon \
    -Dorg.gradle.jvmargs="-Xmx2g -Dfile.encoding=UTF-8" \
    -Pkotlin.compiler.execution.strategy=in-process

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/server/build/libs/server-all.jar app.jar
# Sized for a 512 MB instance: heap capped at 75% of the container limit, single-threaded GC.
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+UseSerialGC"
EXPOSE 8080
CMD ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
