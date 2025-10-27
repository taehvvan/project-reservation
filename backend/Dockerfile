# ========== 1. Build Stage ==========
FROM eclipse-temurin:17-jdk-jammy AS builder
WORKDIR /app

# Maven Wrapper 사용 시
COPY .mvn/ .mvn
COPY mvnw pom.xml ./
RUN ./mvnw dependency:go-offline

COPY src ./src


RUN ./mvnw clean package -DskipTests

# ========== 2. Run Stage ==========
FROM eclipse-temurin:17-jre-jammy
WORKDIR /app

# JAR 파일 복사
COPY --from=builder /app/target/*.jar app.jar
COPY ./data /app/data

ENV SPRING_PROFILES_ACTIVE=prod
ENV RECAPTCHA_SECRET=${RECAPTCHA_SECRET}
EXPOSE 8888
ENTRYPOINT ["java", "-jar", "app.jar"]
