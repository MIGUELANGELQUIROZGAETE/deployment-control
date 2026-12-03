# --- Build: compila y extrae el jar por capas (jarmode tools) ---
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /build
COPY pom.xml .
COPY src ./src
# Las pruebas corren en el pipeline (mvn verify), no al construir la imagen.
RUN --mount=type=cache,target=/root/.m2 mvn -B -DskipTests package \
 && java -Djarmode=tools -jar target/*.jar extract --destination /build/extracted \
 && mv /build/extracted/*.jar /build/extracted/app.jar

# --- Runtime: JRE alpine, usuario no-root (uid 10001) ---
FROM eclipse-temurin:25-jre-alpine
RUN apk upgrade --no-cache \
 && addgroup -g 10001 app && adduser -D -u 10001 -G app app
WORKDIR /app
COPY --from=build --chown=10001:10001 /build/extracted/ ./
USER 10001:10001

# Sin cache AOT (-XX:AOTCacheOutput): el entrenamiento no funciona sin BD, porque Tomcat arranca durante el
# refresh del contexto e instancia el filtro JWT, que depende de JPA y Flyway. Ver README.
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70", "-jar", "app.jar"]
