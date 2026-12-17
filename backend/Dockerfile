FROM eclipse-temurin:21-jdk-jammy AS build
WORKDIR /build
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B -ntp dependency:go-offline
COPY src/main src/main
RUN ./mvnw -B -ntp -Dmaven.test.skip=true package

FROM eclipse-temurin:21-jre-jammy
WORKDIR /app
COPY --from=build --chown=10001:10001 /build/target/*.jar /app/api.jar
USER 10001:10001
ENV SPRING_PROFILES_ACTIVE=prod
ENTRYPOINT ["java","-Xmx192m","-XX:ActiveProcessorCount=1","-XX:+UseSerialGC","-XX:+ExitOnOutOfMemoryError","-jar","/app/api.jar"]
