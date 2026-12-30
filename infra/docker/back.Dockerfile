# Uma receita para todos os serviços Java: docker build --build-arg MODULO=api
FROM eclipse-temurin:25-jdk AS build
ARG MODULO
WORKDIR /app
COPY . .
# O cache do Gradle fica fora da imagem e é reaproveitado entre builds.
RUN --mount=type=cache,target=/root/.gradle,sharing=locked \
    sh ./gradlew --no-daemon ":${MODULO}:bootJar"

FROM eclipse-temurin:25-jre
ARG MODULO
WORKDIR /app
RUN useradd --system --uid 1001 gateway
COPY --from=build /app/${MODULO}/build/libs/app.jar app.jar
USER gateway
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70", "-jar", "app.jar"]
