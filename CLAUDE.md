# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

FMOS is a PoC backend that ingests 10 Hz MQTT telemetry from ~200 vehicles, fans out to a Redis snapshot and a WebSocket dashboard feed. See [`docs/architecture.md`](docs/architecture.md) for the full design (data flow, module layout, profiles).

## Stack

Spring Boot 3.5.14 on Java 21 (Gradle toolchain). Wired in `build.gradle`: spring-boot-starter-web, -data-jpa, -data-redis, spring-kafka, postgresql (runtime), lombok; tests use spring-boot-starter-test and spring-kafka-test (JUnit 5).

## Commands

Use the Gradle wrapper from the project root:

- `./gradlew bootRun` — run the Spring Boot app (default profile is `local`; Docker required so Testcontainers can spin up Postgres/Kafka/Redis/Mosquitto)
- `./gradlew build` — compile, test, assemble jar
- `./gradlew test` — full test suite
- `./gradlew test --tests "com.plantrue.example.fmos.ApplicationTests.contextLoads"` — single test (replace FQN/method)
- `./gradlew clean`
