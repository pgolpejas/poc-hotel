FROM eclipse-temurin:21.0.13.1_2-jre-alpine
ARG VERSION
ARG JAR_FILE=poc-hotel-$VERSION.jar

ADD ${JAR_FILE} poc-hotel.jar

EXPOSE 8080 8081 9999
ENTRYPOINT java -jar poc-hotel.jar
