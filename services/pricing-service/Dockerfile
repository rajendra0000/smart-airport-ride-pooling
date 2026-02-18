FROM eclipse-temurin:21-jdk-alpine
LABEL maintainer="Smart Airport Ride Pooling"
WORKDIR /app
COPY target/*.jar app.jar
EXPOSE 8083
ENTRYPOINT ["java", "-jar", "app.jar"]
