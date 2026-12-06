# 1. Etapa de compilación (Build)
FROM maven:3.9.6-eclipse-temurin-21 AS build
WORKDIR /app

# Copiar archivos de dependencias para aprovechar la caché de Docker
COPY pom.xml .
RUN mvn dependency:go-offline

# Copiar el código fuente y compilar
COPY src ./src
RUN mvn package -DskipTests

# 2. Etapa de ejecución (Runtime)
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# Usuario sin privilegios para ejecutar la aplicación
RUN addgroup -S app && adduser -S app -G app

# Copiar solo el JAR generado en la etapa anterior
COPY --from=build --chown=app:app /app/target/*.jar app.jar
USER app

# Zona horaria de la operación (la app también la fija con APP_ZONA_HORARIA) y
# límite de memoria relativo al contenedor para no exceder planes pequeños.
ENV TZ=America/Lima     APP_ZONA_HORARIA=America/Lima     JAVA_OPTS="-XX:MaxRAMPercentage=75"

# Exponer el puerto por defecto de Spring Boot
EXPOSE 8080

# Docker marca el contenedor como "unhealthy" si la app deja de responder.
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3     CMD wget -q -O /dev/null "http://127.0.0.1:${SERVER_PORT:-${PORT:-8080}}/actuator/health" || exit 1

# Comando para ejecutar la aplicación (exec: Java recibe las señales de parada)
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]