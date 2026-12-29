# Spring Boot 4 Project Guidance

This file provides guidance to Claude Code (claude.ai/code) when working with code with Spring Boot 4.

---

## Stack

- **Framework:** Spring Boot 4.x
- **Language:** Java 25
- **Web Server:** Jetty (replaces Tomcat)
- **Security:** Spring Security — OAuth2 Resource Server + JWT
- **MCP Server:** Spring AI MCP Server (Streamable HTTP, stateless), protected by the Spring Security OAuth2 Resource Server
- **Identity Provider:** Keycloak
- **Database:** PostgreSQL
- **ORM:** Spring Data JPA + Hibernate
- **Audit:** Hibernate Envers
- **Scheduling:** Spring Scheduling + ShedLock (JDBC lock provider)
- **DB Migrations:** Flyway
- **Messaging:** Apache Kafka
- **DTO Mapping:** MapStruct 1.6.3
- **API Documentation:** OpenAPI 3 (SpringDoc — Swagger UI + Scalar)
- **Observability:** Micrometer + OpenTelemetry + Prometheus + Grafana + Tempo
- **Logging:** Logback (JSON) + Loki
- **Email:** JavaMail + Mailpit
- **HTTP Client:** Apache HttpClient 5
- **SOAP:** Spring-WS + JAXB (XSD-generated)
- **Build:** Maven 3.9+
- **Code Quality:** Spotless (Google Java Style)
- **SBOM:** CycloneDX Maven Plugin
- **Containerization:** Podman + Containerfile

---

## Commands

The development commands are in two equivalent entry points: `./dev.sh` (Bash, Linux and macOS) and `.\dev.ps1` (PowerShell, Windows). Each command runs a script under `scripts/unix/` (Bash) or `scripts/win/` (PowerShell). Run `./dev.sh help` for the list; see [Development Scripts](../docs/SETUP.md#development-scripts).

The application reads `collections/.env` by itself (`spring.config.import` in `application.properties`), so no environment variable or Spring profile is needed to run it or to test it from the project root.

### Application

- **Run:** `./dev.sh run` (`mvn spring-boot:run --file pom.xml --settings settings.xml`)
- **Run with the debugger on port 5005:** `./dev.sh debug [port]`
- **Build JAR (skip tests):** `./dev.sh build --skip-tests` (`mvn clean package --file pom.xml --settings settings.xml -DskipTests=true`)
- **Build JAR:** `./dev.sh build` (Infrastructure must be running before executing integration tests)
- **Remove bin/, logs/ and target/:** `./dev.sh clean`

### Testing

- **Run all tests:** `./dev.sh test` (`mvn test --file pom.xml --settings settings.xml`)
- **Run a single test class:** `./dev.sh test -Dtest=<TestClassName>`
- **Generate test coverage report:** `./dev.sh verify` (`mvn clean verify --file pom.xml --settings settings.xml`)

## Precommit

- **Install hooks:** `./dev.sh hooks install` (installs both the `pre-commit` and the `commit-msg` hooks)
- **Autoupdate:** `./dev.sh hooks update`
- **Run All Hooks:** `./dev.sh hooks run`

### Code Quality

- **Apply Google Java code formatting:** `./dev.sh format` (`mvn spotless:apply --file pom.xml --settings settings.xml`)

### Local Infrastructure

- **Prerequisite:** the compose commands are always `podman compose`, never bare `docker-compose` or `podman-compose`. Podman chooses the provider (docker-compose or podman-compose), and the scripts work with both: they find the containers by the Compose labels, never by name. See [Compose provider](../docs/SETUP.md#compose-provider).
- **Start and wait for the health checks:** `./dev.sh infra up`
- **Stop and keep the data:** `./dev.sh infra stop`
- **Remove containers, network and volumes of the project:** `./dev.sh infra down` (exports the Keycloak realm first; add `--skip-export` to skip it). It never touches containers, images or volumes of other projects.
- **Export the Keycloak realm:** `./dev.sh infra export`
- **Start the application container too:** `./dev.sh app up` / `./dev.sh app stop`

---

## Skills

Use matching skill files under `.claude/skills/`. Each skill encodes a repeatable workflow; invoke them by name when the task matches.

- **`/commit-conventional`**: Generates a Conventional Commits-compliant commit message based on staged changes.
- **`/update-maven-deps`**: Updates Maven dependencies to their latest compatible versions and verifies the build is not broken.
- **`/update-docker-images`**: Updates container image tags in Podman Compose files to their latest available versions and verifies the local infrastructure starts correctly.
- **`/update-precommit-hooks`**: Updates all pre-commit hook revisions to their latest versions, verifies Python compatibility for Python-based hooks, and reverts incompatible updates to the highest compatible revision.

---

## Conventions

- **Code style:** Google Java Style enforced by Spotless. Run the [Apply Google Java code formatting](#code-quality) command before committing; the pre-commit hook will reject non-formatted code.
- **Commits:** Conventional Commits format enforced by pre-commit. Use `/commit-conventional` skill to generate the commit message.
- **Spring Profiles:** Local development and testing use the `default` profile only: no OS-specific profile exists. The local files go under `${java.io.tmpdir}/spring-lessons/fs` (`.../test/fs` for the tests).
  - **Container/CI:** `-Dspring.profiles.active=runtime` (all config injected via env vars)
- **Test coverage:** JaCoCo measures test coverage at build time. See [Generate test coverage report](#testing). The build fails in the `verify` phase if coverage drops below 95% of lines or 80% of branches (`default-check` execution of `jacoco-maven-plugin` in `pom.xml`) — do not disable, lower or bypass these thresholds. Report available at `target/site/jacoco/index.html`.
- **Local infrastructure:** Podman Compose manages all required services (PostgreSQL, Kafka, Keycloak, observability stack). Infrastructure must be running before executing integration tests. See [Local Infrastructure commands](#local-infrastructure).
- **Project layout — special folders:** The following directories have a specific role and must be used consistently:
  - **`bin/`**: Stores compiled binaries (JAR or native image). Never commit its contents.
  - **`logs/`**: Stores application logs generated during local testing. Never commit its contents.
  - **`docs/`**: Contains project documentation. Must be updated whenever a new feature is developed.
  - **`collections/`**: Contains Podman Compose files, `.env` files, and the configuration of the local services. Required for local infrastructure.
  - **`scripts/`**: Contains the scripts that `dev.sh` and `dev.ps1` run. `scripts/unix/` holds the Bash versions (`.sh`, Bash 3.2, LF) and `scripts/win/` the PowerShell versions (`.ps1`, PowerShell 5.1 and 7+, CRLF), each folder with its shared helpers in `lib/`. Every operation has both versions, with the same arguments, messages and exit codes: change both together.
