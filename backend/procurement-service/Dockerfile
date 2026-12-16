# jar 는 CI 에서 빌드한다: ./gradlew :procurement-service:bootJar
# 이미지 빌드: docker build -t procurement-service backend/procurement-service
FROM eclipse-temurin:25-jre
WORKDIR /app
COPY build/libs/*.jar app.jar
EXPOSE 8083
ENTRYPOINT ["java", "-jar", "app.jar"]
