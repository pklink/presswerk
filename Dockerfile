FROM --platform=$BUILDPLATFORM node:26-bookworm-slim AS frontend-build
WORKDIR /workspace
COPY frontend/package*.json frontend/
RUN npm --prefix frontend ci --no-audit --no-fund
COPY frontend/css frontend/css
COPY frontend/vendor frontend/vendor
COPY frontend/index.html frontend/graphiql.html frontend/vite.config.js frontend/
COPY frontend/src frontend/src
COPY src/main/resources/messages*.properties src/main/resources/
COPY gradle.properties ./
ARG VITE_DEFAULT_LANGUAGES
ARG VITE_DEFAULT_CURRENCY
RUN npm --prefix frontend run build:spa

FROM caddy:2.11-alpine AS frontend
COPY Caddyfile /etc/caddy/Caddyfile
COPY --from=frontend-build /workspace/frontend/dist /srv

FROM --platform=$BUILDPLATFORM eclipse-temurin:25-jdk-noble AS backend-build
WORKDIR /workspace
COPY gradlew gradle.properties settings.gradle build.gradle ./
COPY gradle gradle
COPY src/main src/main
RUN ./gradlew --no-daemon installDist

FROM eclipse-temurin:25-jre-noble AS backend
RUN install -d -o 65534 -g 65534 /data
WORKDIR /app
COPY --from=backend-build /workspace/build/install/presswerk ./

ENV MICRONAUT_SERVER_HOST=0.0.0.0 \
    DATABASE_PATH=/data/presswerk.db
USER 65534:65534
EXPOSE 4000
CMD ["/app/bin/presswerk"]
