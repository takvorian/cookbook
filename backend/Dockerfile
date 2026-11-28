# Built by CI after "gradlew bootJar"; the jar already contains the Android APK.
FROM eclipse-temurin:25-jre

RUN groupadd --system cookbook && useradd --system --gid cookbook --uid 10001 cookbook
WORKDIR /app
COPY build/libs/cookbook-*.jar app.jar

ENV TZ=Europe/Berlin \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
USER cookbook
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
