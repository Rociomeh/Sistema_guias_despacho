# Etapa 1: Compilación de la aplicación con Maven
FROM maven:3.9.6-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn clean package -DskipTests

# Etapa 2: Imagen de ejecución ligera
FROM eclipse-temurin:17-jre-jammy
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar

# Creación explícita del punto de montaje para el volumen de AWS EFS
RUN mkdir -p /app/efs

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]