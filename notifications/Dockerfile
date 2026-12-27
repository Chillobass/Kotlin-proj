FROM gradle:8.14.3-jdk21 AS build
WORKDIR /workspace
COPY . .
RUN --mount=type=cache,target=/home/gradle/.gradle,sharing=locked \
    gradle :notifications:bootJar --no-daemon

FROM eclipse-temurin:21-jre-jammy
RUN groupadd --system tenderhub && useradd --system --gid tenderhub tenderhub
WORKDIR /app
COPY --from=build /workspace/notifications/build/libs/tenderhub-notifications.jar /app/tenderhub.jar
USER tenderhub
EXPOSE 9090
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/tenderhub.jar"]
