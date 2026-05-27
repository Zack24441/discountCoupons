# Runs the application as a fat JAR. Build it first:  ./gradlew shadowJar
FROM eclipse-temurin:21-jre AS runtime
WORKDIR /app
COPY build/libs/*-all.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
