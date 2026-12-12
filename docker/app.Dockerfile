FROM eclipse-temurin:25-jdk AS builder

WORKDIR /workspace

COPY gradlew gradle.properties settings.gradle.kts build.gradle.kts ./
COPY gradle/ gradle/
COPY build-logic/ build-logic/
COPY config/ config/

COPY parent/build.gradle.kts parent/
COPY bom/build.gradle.kts bom/
COPY api/build.gradle.kts api/
COPY common/build.gradle.kts common/
COPY domain/build.gradle.kts domain/
COPY persistence/build.gradle.kts persistence/
COPY messaging/build.gradle.kts messaging/
COPY app/build.gradle.kts app/
COPY test/build.gradle.kts test/
COPY integration/build.gradle.kts integration/
COPY frontend/build.gradle.kts frontend/

COPY api/src/ api/src/
COPY common/src/ common/src/
COPY domain/src/ domain/src/
COPY persistence/src/ persistence/src/
COPY messaging/src/ messaging/src/
COPY app/src/ app/src/

RUN chmod +x gradlew && ./gradlew :app:bootJar -x test --no-daemon

RUN set -eu; \
    found=""; \
    count=0; \
    for jar in app/build/libs/app-*.jar; do \
        case "$jar" in \
            *-plain.jar) continue ;; \
        esac; \
        [ -f "$jar" ] || continue; \
        found="$jar"; \
        count=$((count + 1)); \
    done; \
    [ "$count" -eq 1 ]; \
    cp "$found" /workspace/app.jar

FROM eclipse-temurin:25-jre-alpine

RUN addgroup -g 10001 -S merkhet && \
    adduser -u 10001 -G merkhet -S -D -H merkhet

WORKDIR /app

COPY --from=builder --chown=10001:10001 /workspace/app.jar /app/app.jar
RUN chmod 0444 /app/app.jar

USER 10001:10001

EXPOSE 8080 8081

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
