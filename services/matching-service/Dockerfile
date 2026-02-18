FROM eclipse-temurin:21-jdk-alpine
LABEL maintainer="Smart Airport Ride Pooling"
WORKDIR /app
COPY target/*.jar app.jar
EXPOSE 8081
ENTRYPOINT ["java", "-Dspring.profiles.active=seeder", "-jar", "app.jar"]
