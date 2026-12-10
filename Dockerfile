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
# MaxRAMPercentage: la JVM toma la memoria del contenedor, no la de la maquina entera.
# JAVA_OPTS se pisa desde la plataforma: con 512 MB (Render gratis) conviene dejarle menos al heap,
# porque la JVM usa mas memoria aparte (metaspace, threads). Ver render.yaml
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75"
# sh -c para que $JAVA_OPTS se expanda; exec para que java sea el proceso 1 y reciba el SIGTERM
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
