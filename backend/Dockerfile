# syntax=docker/dockerfile:1

# Étape 1 : compilation. Les tests tournent dans la CI (Testcontainers a besoin de Docker), pas ici.
FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /workspace
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN ./mvnw -B -q dependency:go-offline
COPY config/ config/
COPY src/ src/
RUN ./mvnw -B -q package -DskipTests \
    && java -Djarmode=tools -jar target/sharevault-*.jar extract --layers --launcher --destination extracted

# Étape 2 : image d'exécution minimale, sans JDK ni sources, avec un utilisateur non root.
FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S sharevault && adduser -S sharevault -G sharevault \
    && mkdir -p /data/files && chown sharevault:sharevault /data/files
WORKDIR /app
COPY --from=build /workspace/extracted/dependencies/ ./
COPY --from=build /workspace/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/extracted/application/ ./
USER sharevault
ENV STORAGE_ROOT=/data/files \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
EXPOSE 8080
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
