# syntax=docker/dockerfile:1
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
COPY src/main/ src/main/
RUN --mount=type=cache,target=/root/.m2 \
    sed -i 's/\r$//' mvnw && sh ./mvnw -B -ntp -Dmaven.test.skip=true package && \
    cp target/*.jar /tmp/app.jar

FROM eclipse-temurin:21-jre-jammy
WORKDIR /app
COPY --from=build --chown=10001:10001 /tmp/app.jar /app/app.jar
USER 10001:10001
ENV HOME=/tmp
EXPOSE 8080
ENTRYPOINT ["java","-Duser.home=/tmp","-jar","/app/app.jar"]
