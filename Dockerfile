FROM maven:3.9-eclipse-temurin-21-alpine AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn clean package -Dmaven.test.skip=true

FROM eclipse-temurin:21-jre-alpine
RUN apk add --no-cache dumb-init
RUN addgroup -g 1000 spring && adduser -u 1000 -G spring -s /bin/sh -D spring

ENV TZ=Asia/Kolkata
WORKDIR /app

RUN mkdir -p /app/logs && chown -R spring:spring /app/logs

COPY --from=build --chown=spring:spring /app/target/*SNAPSHOT.jar app.jar

USER spring:spring
EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=3s --start-period=40s --retries=3 \
    CMD wget --no-verbose --tries=1 --spider http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["dumb-init", "--"]
CMD ["java", "-XX:+UseContainerSupport", "-XX:MaxRAMPercentage=75.0", "-jar", "app.jar"]
