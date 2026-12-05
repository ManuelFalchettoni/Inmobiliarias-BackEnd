# Imagen de la API para produccion. Dos etapas: la primera compila con el JDK y Maven, la segunda
# solo lleva el JRE y el jar, asi la imagen final no tiene ni el codigo ni Maven.
#   docker build -t zaguan-api .
#   docker run -p 8080:8080 --env-file .env zaguan-api
# Las variables que hacen falta estan en el README (seccion Produccion)

FROM eclipse-temurin:21-jdk AS build
WORKDIR /build
# Primero solo el pom: mientras no cambien las dependencias, Docker reusa esta capa y no las
# vuelve a bajar en cada build
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -q -B dependency:go-offline
COPY src src
# Los tests corren antes, en la compu o en CI: necesitan MySQL y MinIO, que aca no hay
RUN ./mvnw -q -B -DskipTests package

FROM eclipse-temurin:21-jre
WORKDIR /app
# Sin root: si alguien explota la app, no es root dentro del contenedor
RUN groupadd --system app && useradd --system --gid app app
COPY --from=build /build/target/zaguan-inmobiliarias-*.jar app.jar
USER app
ENV SPRING_PROFILES_ACTIVE=prod
EXPOSE 8080
# MaxRAMPercentage: la JVM toma la memoria del contenedor, no la de la maquina entera
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
