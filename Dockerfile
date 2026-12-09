FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml ./
COPY src ./src
RUN mvn -B -DskipTests package

FROM eclipse-temurin:17-jre-jammy
WORKDIR /app
RUN groupadd --system smartbusiness && useradd --system --gid smartbusiness smartbusiness
COPY --from=build --chown=smartbusiness:smartbusiness /build/target/smartbusiness-backend-0.0.1-SNAPSHOT.jar /app/app.jar
USER smartbusiness
EXPOSE 8080
ENV SPRING_PROFILES_ACTIVE=prod
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
