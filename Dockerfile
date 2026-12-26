FROM --platform=$BUILDPLATFORM node:26-bookworm-slim AS frontend
WORKDIR /workspace
COPY frontend/package*.json frontend/
RUN npm --prefix frontend ci --no-audit --no-fund
COPY frontend/css frontend/css
COPY frontend/vendor frontend/vendor
COPY frontend/index.html frontend/vite.config.js frontend/
COPY frontend/src frontend/src
COPY src/main/resources/messages*.properties src/main/resources/
RUN npm --prefix frontend run build:spa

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
COPY --from=frontend /workspace/frontend/dist ./spa

ENV MICRONAUT_SERVER_HOST=0.0.0.0 \
    DATABASE_PATH=/data/presswerk.db \
    PRESSWERK_FRONTEND_DIST_DIRECTORY=/app/spa
USER 65534:65534
EXPOSE 4000
CMD ["/app/bin/presswerk"]
