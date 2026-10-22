FROM eclipse-temurin:17-jdk-alpine AS build
WORKDIR /app
COPY backend/pom.xml .
COPY backend/src ./src
RUN apk add --no-cache maven && mvn package -DskipTests -q

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=build /app/target/wycena-api-0.0.1-SNAPSHOT.jar app.jar
COPY geoportal.crt /tmp/geoportal.crt
RUN keytool -import -alias geoportal -cacerts -file /tmp/geoportal.crt -storepass changeit -noprompt && rm /tmp/geoportal.crt
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
