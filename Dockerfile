FROM eclipse-temurin:17-jdk AS builder
WORKDIR /app

# Define Build Args
ARG Version=0.0.1

# Copy the build and sources. Gradle 9 cannot configure the build before every module directory exists.
COPY gradlew settings.gradle.kts build.gradle.kts gradle.properties ./
COPY gradle gradle
COPY buildSrc buildSrc
COPY app app
COPY libs libs

# Build the fat jar with the Gradle wrapper (Gradle 9 needs JDK 17+)
RUN ./gradlew --no-daemon :app:buildFatJar -x test -x detekt -x copyGitHooks -x installGitHooks -Pversion=$Version

FROM eclipse-temurin:17-jre

WORKDIR /app

ARG CONTAINER_USER_NAME=otpjen

# Create non-root user
RUN groupadd --system ${CONTAINER_USER_NAME} \
    && useradd --system --gid ${CONTAINER_USER_NAME} --home-dir /home/${CONTAINER_USER_NAME} \
       --shell /bin/false ${CONTAINER_USER_NAME}

# Copy the build artifact from the build stage
COPY --from=builder /app/app/build/libs/app-all.jar ./app-all.jar

EXPOSE 8080

# Use non-root user and start
USER $CONTAINER_USER_NAME

ENTRYPOINT ["java", "-jar", "app-all.jar"]
