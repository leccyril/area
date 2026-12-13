FROM maven:3.9.16-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q package -DskipTests

FROM eclipse-temurin:21.0.13.1_2-jre-alpine-3.24
RUN addgroup -S -g 10001 app && adduser -S -u 10001 -G app app \
    && mkdir -p /run/perimeter && chown app:app /run/perimeter
COPY --from=build /src/target/perimeter-backend.jar /app/perimeter-backend.jar
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=60", "-XX:+ExitOnOutOfMemoryError", "-Duser.timezone=UTC", "-jar", "/app/perimeter-backend.jar"]
