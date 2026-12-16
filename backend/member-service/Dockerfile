# jar 는 CI 에서 빌드한다: ./gradlew :member-service:bootJar
# 이미지 빌드: docker build -t member-service backend/member-service
FROM eclipse-temurin:25-jre
WORKDIR /app
COPY build/libs/*.jar app.jar
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "app.jar"]
