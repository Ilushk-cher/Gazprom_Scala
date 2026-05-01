FROM sbtscala/scala-sbt:eclipse-temurin-21.0.8_9_1.11.6_3.3.6 AS build
WORKDIR /app
COPY project ./project
COPY build.sbt .
COPY src ./src
RUN sbt assembly || sbt assembly

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/scala-3.3.6/gazprom-scala-test.jar /app/app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
CMD ["api"]
