# Architecture

- [Project Structure](#project-structure)
- [API Versioning](#api-versioning)
- [Security](#security)
- [Database](#database)
- [Audit Trail](#audit-trail)
- [Observability](#observability)

---

## Project Structure

```text
src/main/java/com/personal/springlessons/
├── controller/
│   ├── books/              # BooksRestController + IBooksRestController
│   ├── items/              # ItemsRestController + IItemsRestController
│   └── CommonRestControllerAdvice.java
├── service/
│   ├── books/              # BooksService
│   ├── items/              # ItemsService
│   └── email/              # EmailService
├── component/
│   ├── kafka/              # ItemsKafkaListener
│   │   └── filter/         # UploadItemsRecordFilter, DeleteItemsRecordFilter
│   ├── access/             # CustomAuthenticationEntryPoint, CustomAccessDeniedHandler
│   ├── mapper/             # MapStruct mappers (BookMapper, ItemsMapper)
│   ├── httpclient/         # AccountsClient (REST client)
│   ├── event/              # Spring Application Events
│   ├── interceptor/        # HTTP interceptors
│   └── filter/             # Servlet filters
├── config/
│   ├── SecurityConfig.java
│   ├── WebMvcConfig.java
│   ├── KafkaTopicsConfig.java
│   ├── AppPropertiesConfig.java
│   ├── RestClientConfig.java
│   └── ...
├── model/
│   ├── entity/
│   │   ├── books/          # BooksEntity
│   │   ├── items/          # ItemsEntity, OrderItemsEntity
│   │   └── revision/       # CustomRevisionEntity (Envers)
│   ├── dto/                # BookDTO, OrderItemsDTO, ItemDTO, ...
│   ├── lov/                # Channel, Genre, ItemStatus (enums)
│   └── csv/                # CSV models for import/export
├── repository/
│   ├── books/              # IBooksRepository
│   └── items/              # IItemsRepository, IOrderItemsRepository
├── endpoint/               # SOAP endpoint (PlatformHistoryEndpoint)
├── exception/              # Custom exception hierarchy
└── util/                   # Utility classes
```

---

## API Versioning

**Strategy:** Native Spring Framework 7 header-based versioning via `WebMvcConfigurer.configureApiVersioning()`.

All versioned endpoints require the `API-Version` request header. Requests that omit the header receive `400 Bad Request` (`MissingApiVersionException`).

### Configuration

```java
// WebMvcConfig.java
configurer.useRequestHeader("API-Version");
```

### Controller declaration

The version is declared once at the interface level via the `version` attribute on `@RequestMapping`. The path no longer carries a version prefix:

```java
@RequestMapping(path = "/books", version = "1")
public interface IBooksRestController { ... }
```

### Request example

```http
GET /spring-app/books HTTP/1.1
Authorization: Bearer <token>
API-Version: 1
```

### Version routing flow

```text
HTTP Request
     │
     ▼
Spring Security Filter Chain  ──► 401 / 403 if unauthenticated/unauthorized
     │
     ▼
DispatcherServlet → HandlerMapping
     │
     ├── API-Version header present and valid  ──► route to handler
     └── API-Version header missing or invalid ──► 400 MissingApiVersionException
```

---

## Security

**Strategy:** Stateless OAuth2 Resource Server. No sessions, no CSRF.

```text
Client ──── Bearer JWT ────► Spring Security Filter Chain
                                        │
                                        ▼
                             JWT validation (JWK endpoint)
                                        │
                              ┌─────────▼──────────┐
                              │   Keycloak realm   │
                              └────────────────────┘
                                        │
                                  JWT claims extracted
                                        │
                              @PreAuthorize scope check
                              e.g. hasAuthority('SCOPE_books:get')
```

### Roles × Scopes Matrix

| Scope | Type | `api-books-admin` | `api-books-writer` | `api-books-reader` | `api-items-admin` | `api-items-writer` | `api-items-reader` |
| --- | :-: | :-: | :-: | :-: | :-: | :-: | :-: |
| `books:get` | READ | X | X | X | | | |
| `books:download` | READ | X | X | X | | | |
| `books:save` | WRITE | X | X | | | | |
| `books:update` | WRITE | X | X | | | | |
| `books:upload` | WRITE | X | X | | | | |
| `books:delete` | DELETE | X | | | | | |
| `items:get` | READ | | | | X | X | X |
| `items:upload` | WRITE | | | | X | X | |
| `items:delete` | DELETE | | | | X | | |

### Client Applications × Roles Matrix

| Client Application | `api-books-admin` | `api-books-writer` | `api-books-reader` | `api-items-admin` | `api-items-writer` | `api-items-reader` |
| --- | :-: | :-: | :-: | :-: | :-: | :-: |
| `client-id-books-admin` | X | | | | | |
| `client-id-books-writer` | | X | | | | |
| `client-id-books-reader` | | | X | | | |
| `client-id-items-admin` | | | | X | | |
| `client-id-items-writer` | | | | | X | |
| `client-id-items-reader` | | | | | | X |

---

## Database

**Engine:** PostgreSQL

### Schema Layout

| Schema | Purpose |
| --- | --- |
| `spring_app` | Application tables (books, items, order_items) |
| `history` | Envers audit tables (books_audit, revinfo) |
| `flyway` | Flyway migration metadata |

### Flyway Migrations

Managed via `spring.flyway.*`. Scripts live in `src/main/resources/db/`.

`V2` creates `grafanareader`, the read-only role used by the Grafana PostgreSQL datasource, and `V9` sets its password from the Flyway placeholder `grafana_reader_password`. Every profile reads the placeholder from the `GRAFANA_READER_PASSWORD` environment variable, defined in `collections/.env` for local development and passed to the Grafana container as well. The value must not contain single quotes, because Flyway writes it inside a SQL string literal.

PostgreSQL requires a password for every TCP connection: the local container no longer runs in `trust` mode.

The migrations have two requirements on the database:

- it must be named `spring`, because `V2` grants `CONNECT` on it by name. The local JDBC URL, `collections/postgresql/sql/setup.sql` and the Grafana datasource use the same name;
- the application user needs the `CREATEROLE` privilege, because `V2` creates the role and `V9` changes its password. In the local container the application user is the superuser created by the PostgreSQL image.

`V2` stays as it is: changing an applied migration changes its checksum, and Flyway would refuse every database where it already ran.

---

## Audit Trail

Implemented with **Hibernate Envers** (`@Audited`).

Currently audited entities: `BooksEntity`.

**How it works:**

1. Every INSERT / UPDATE / DELETE on `spring_app.books` creates a revision record in `history.revinfo`.
2. The corresponding snapshot is stored in `history.books_audit`.
3. `CustomRevisionEntity` enriches each revision with request metadata (IP, OAuth2 client, username, URI, HTTP method) captured by `CustomRevisionEntityListener`.

```text
HTTP Request
     │
     ├── (IP, clientId, username, requestUri, method)
     │            captured by CustomRevisionEntityListener
     ▼
history.revinfo       ──────  history.books_audit
(rev, revtstmp,              (rev, revtype, book fields...)
 ipAddress, clientId,
 username, requestUri,
 httpMethod)
```

Setting `store_data_at_delete = true` ensures book data is preserved even after deletion.

---

## Observability

Full three-pillar observability (metrics, traces, logs) via OpenTelemetry.

### Architecture

```mermaid
flowchart LR
    app["Spring App<br/>Micrometer Observations<br/>(@Observed, spans)"]
    sdk["OpenTelemetry SDK"]
    otelcol["OTLP Collector"]
    jaeger["Jaeger"]
    prometheus["Prometheus"]
    loki["Loki"]
    grafana["Grafana"]

    app --> sdk
    sdk -->|"OTLP/HTTP :4318"| otelcol
    otelcol -->|"traces"| jaeger
    otelcol -->|"metrics<br/>(scraped from :8889)"| prometheus
    otelcol -->|"logs"| loki
    jaeger --> grafana
    prometheus --> grafana
    loki --> grafana
```

The application pushes traces, metrics and logs to the collector over OTLP. Prometheus scrapes the collector's Prometheus exporter (`otelcol:8889`) and Mailpit; it does not scrape the application. The `/actuator/prometheus` endpoint is still exposed on the management port for manual inspection.

---

[← Back to README](../README.md)
