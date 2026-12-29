# Build context: repository root.  docker build -f server/Dockerfile .
FROM eclipse-temurin:21-jdk AS build
WORKDIR /src
ENV TEND_SKIP_ANDROID=1
COPY gradlew settings.gradle.kts build.gradle.kts gradle.properties ./
COPY gradle gradle
COPY core core
COPY server server
RUN ./gradlew --no-daemon -q :server:installDist :core:jsNodeProductionLibraryDistribution

FROM node:26-slim AS web
WORKDIR /src/web
COPY web/package.json web/package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY web ./
COPY --from=build /src/core/build/dist/js/productionLibrary /src/core/build/dist/js/productionLibrary
RUN npm run build

FROM eclipse-temurin:21-jre
RUN useradd --system --uid 10001 tend && mkdir -p /data && chown tend /data
COPY --from=build /src/server/build/install/server /app
COPY --from=web /src/web/dist /app/web
USER tend
ENV TEND_DB_PATH=/data/tend.db PORT=8080
EXPOSE 8080
# bash, because /dev/tcp is its feature and sh is dash here.
HEALTHCHECK --interval=1m --timeout=5s CMD ["bash", "-c", "exec 3<>/dev/tcp/127.0.0.1/8080 && printf 'GET /healthz HTTP/1.0\\r\\n\\r\\n' >&3 && grep -q ok <&3"]
ENTRYPOINT ["/app/bin/server"]
