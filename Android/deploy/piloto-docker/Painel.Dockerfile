FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /src
COPY java/br/com/luminous/Dashboard.java .
COPY resources/ resources/
RUN javac -encoding UTF-8 --release 17 -d classes Dashboard.java && \
    jar --create --file /dashboard.jar --main-class br.com.luminous.Dashboard -C classes . -C resources .

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=build /dashboard.jar .
USER 10001:10001
ENTRYPOINT ["/bin/sh", "-c", "export LUMINOUS_WEB_KEYSTORE_PASSWORD=$(cat /run/secrets/tls_senha); exec java -jar /app/dashboard.jar"]
