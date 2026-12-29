# Spring Boot Lessons

## Index

- [Setup & Requirements](docs/SETUP.md)
- [Architecture](docs/ARCHITECTURE.md)
- [Backlog](docs/BACKLOG.md)
- [Claude](.claude/CLAUDE.md)

---

## Description

Spring Lessons is a personal reference project built with **Spring Boot 4.x** and **Java 25**, designed to explore and consolidate modern enterprise development patterns in a single, runnable application.

The project covers a wide range of topics: REST API design with native Spring Framework 7 header-based versioning and OAuth2/JWT security via Keycloak, asynchronous event processing with Apache Kafka, relational persistence with JPA and Hibernate, database migration with Flyway, full audit trail via Hibernate Envers, scheduled jobs coordinated across instances with ShedLock, distributed tracing and metrics with OpenTelemetry, CSV-based bulk import/export, and an MCP server built with Spring AI that exposes the same operations to AI assistants, protected by OAuth through Keycloak. The entire supporting infrastructure (database, broker, identity provider, observability stack) runs locally via Podman Compose.

It serves as a hands-on lab for learning and experimenting with the Spring ecosystem and its integrations.

---

## Quick Start

With the [requirements](docs/SETUP.md#build-requirements) installed, start the local infrastructure and run the application from the project root:

```bash
./dev.sh infra up   # .\dev.ps1 infra up on Windows
./dev.sh run        # or run SpringLessonsApplication from your IDE
```

`./dev.sh help` lists every command. See [Development Scripts](docs/SETUP.md#development-scripts) and [Run and Debug from an IDE](docs/SETUP.md#run-and-debug-from-an-ide).
