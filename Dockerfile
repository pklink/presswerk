FROM --platform=$BUILDPLATFORM node:24-bookworm-slim AS node
FROM --platform=$BUILDPLATFORM eclipse-temurin:25-jdk-noble AS builder

COPY --from=node /usr/local/bin/node /usr/local/bin/node
COPY --from=node /usr/local/lib/node_modules/npm /usr/local/lib/node_modules/npm
RUN ln -s /usr/local/lib/node_modules/npm/bin/npm-cli.js /usr/local/bin/npm

WORKDIR /workspace
COPY gradlew gradle.properties settings.gradle build.gradle ./
COPY gradle gradle
COPY assets/package*.json assets/
RUN ./gradlew --no-daemon npmCi

COPY assets/css assets/css
COPY assets/vendor assets/vendor
COPY assets/index.html assets/vite.config.js assets/
COPY assets/src assets/src
COPY src/main src/main
RUN ./gradlew --no-daemon installDist

FROM eclipse-temurin:25-jre-noble
RUN install -d -o 65534 -g 65534 /data
WORKDIR /app
COPY --from=builder /workspace/build/install/presswerk ./

ENV MICRONAUT_SERVER_HOST=0.0.0.0 \
    DATABASE_PATH=/data/presswerk.db
USER 65534:65534
EXPOSE 4000
CMD ["/app/bin/presswerk"]
