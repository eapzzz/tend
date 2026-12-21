# Build context: repository root.  docker build -f server/Dockerfile .
FROM eclipse-temurin:21-jdk AS build
WORKDIR /src
ENV TEND_SKIP_ANDROID=1
COPY gradlew settings.gradle.kts build.gradle.kts gradle.properties ./
COPY gradle gradle
COPY core core
COPY server server
RUN ./gradlew --no-daemon -q :server:installDist

FROM eclipse-temurin:21-jre
RUN useradd --system --uid 10001 tend && mkdir -p /data && chown tend /data
COPY --from=build /src/server/build/install/server /app
USER tend
ENV TEND_DB_PATH=/data/tend.db PORT=8080
EXPOSE 8080
# bash, because /dev/tcp is its feature and sh is dash here.
HEALTHCHECK --interval=1m --timeout=5s CMD ["bash", "-c", "exec 3<>/dev/tcp/127.0.0.1/8080 && printf 'GET /healthz HTTP/1.0\\r\\n\\r\\n' >&3 && grep -q ok <&3"]
ENTRYPOINT ["/app/bin/server"]
