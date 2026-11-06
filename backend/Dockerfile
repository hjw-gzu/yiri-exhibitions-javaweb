ARG MAVEN_IMAGE=maven:3.9-eclipse-temurin-21
ARG JRE_IMAGE=eclipse-temurin:21-jre
FROM ${MAVEN_IMAGE} AS build
WORKDIR /src
COPY scripts/maven-settings.xml settings.xml
COPY backend/pom.xml .
COPY backend/HealthProbe.java .
RUN javac HealthProbe.java
COPY backend/src src
RUN mvn -B -s settings.xml package
FROM ${JRE_IMAGE}
WORKDIR /app
COPY --from=build /src/target/exhibition-backend-1.0.0.jar /app/application.jar
COPY --from=build /src/HealthProbe.class /app/
RUN mkdir -p /app/storage && chown 10001:10001 /app/storage
COPY --chown=10001:10001 backend/storage/demo /app/storage/demo
USER 10001:10001
ENV SPRING_PROFILES_ACTIVE=prod FILE_STORAGE_ROOT=/app/storage TZ=Asia/Shanghai
EXPOSE 8080
ENTRYPOINT ["java","-jar","/app/application.jar"]
