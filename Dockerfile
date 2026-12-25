FROM --platform=$BUILDPLATFORM node:24-bookworm-slim AS frontend
WORKDIR /workspace
COPY assets/package*.json assets/
RUN npm --prefix assets ci --no-audit --no-fund
COPY assets/css assets/css
COPY assets/vendor assets/vendor
COPY assets/index.html assets/vite.config.js assets/
COPY assets/src assets/src
COPY src/main/resources/messages*.properties src/main/resources/
RUN npm --prefix assets run build:spa

FROM --platform=$BUILDPLATFORM eclipse-temurin:25-jdk-noble AS backend
WORKDIR /workspace
COPY gradlew gradle.properties settings.gradle build.gradle ./
COPY gradle gradle
COPY src/main src/main
RUN ./gradlew --no-daemon installDist

FROM eclipse-temurin:25-jre-noble
RUN install -d -o 65534 -g 65534 /data
WORKDIR /app
COPY --from=backend /workspace/build/install/presswerk ./
COPY --from=frontend /workspace/assets/dist ./spa

ENV MICRONAUT_SERVER_HOST=0.0.0.0 \
    DATABASE_PATH=/data/presswerk.db \
    PRESSWERK_SPA_DIRECTORY=/app/spa
USER 65534:65534
EXPOSE 4000
CMD ["/app/bin/presswerk"]
