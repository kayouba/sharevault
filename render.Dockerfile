# syntax=docker/dockerfile:1
# Image unique pour l'offre gratuite de Render : Spring Boot sert l'API et le front Angular.
# En local, Docker Compose garde l'architecture complète (Nginx devant le backend).

# Étape 1 : build de production Angular. Lint et tests tournent dans la CI.
FROM node:24-alpine AS frontend
WORKDIR /app
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
RUN npx ng build --configuration production

# Étape 2 : compilation du backend, avec le front copié dans les ressources statiques de Spring.
FROM eclipse-temurin:21-jdk-alpine AS backend
WORKDIR /workspace
COPY backend/.mvn/ .mvn/
COPY backend/mvnw backend/pom.xml ./
RUN ./mvnw -B -q dependency:go-offline
COPY backend/config/ config/
COPY backend/src/ src/
COPY --from=frontend /app/dist/frontend/browser/ src/main/resources/static/
RUN ./mvnw -B -q package -DskipTests \
    && java -Djarmode=tools -jar target/sharevault-*.jar extract --layers --destination extracted \
    && mv extracted/application/sharevault-*.jar extracted/application/sharevault.jar

# Étape 3 : image d'exécution minimale, utilisateur non root, fichiers stockés en base.
# L'offre gratuite n'accorde qu'un dixième de CPU : sans réglage, Spring Boot y démarre en plus de 5 minutes.
# Compilateur JIT C1 seul et GC série : moins de travail au démarrage, suffisant pour un trafic de démo.
FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S sharevault && adduser -S sharevault -G sharevault
WORKDIR /app
COPY --from=backend /workspace/extracted/dependencies/ ./
COPY --from=backend /workspace/extracted/spring-boot-loader/ ./
COPY --from=backend /workspace/extracted/snapshot-dependencies/ ./
COPY --from=backend /workspace/extracted/application/ ./
ENV SPRING_PROFILES_ACTIVE=render-free \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:TieredStopAtLevel=1 -XX:+UseSerialGC"
# Cache CDS : un démarrage d'entraînement sans base enregistre les classes chargées, relues ensuite à chaque démarrage.
# Les valeurs de cet entraînement sont aléatoires et jetées : ce ne sont pas les secrets de production.
RUN DB_HOST=localhost DB_NAME=cds DB_USERNAME=cds DB_PASSWORD=cds \
    JWT_SECRET="$(head -c 48 /dev/urandom | base64)" IP_HASH_SALT="$(head -c 32 /dev/urandom | base64)" \
    java -XX:ArchiveClassesAtExit=sharevault.jsa -Dspring.context.exit=onRefresh \
      -Dspring.flyway.enabled=false -Dspring.jpa.hibernate.ddl-auto=none \
      -Dspring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect \
      -Dspring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access=false \
      -jar sharevault.jar
USER sharevault
EXPOSE 8080
ENTRYPOINT ["java", "-XX:SharedArchiveFile=sharevault.jsa", "-jar", "sharevault.jar"]
