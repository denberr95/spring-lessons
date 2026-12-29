# Architecture

- [Project Structure](#project-structure)
- [API Versioning](#api-versioning)
- [Security](#security)
- [MCP Server](#mcp-server)
- [Database](#database)
- [Audit Trail](#audit-trail)
- [Books Validation](#books-validation)
- [Items Processing](#items-processing)
- [Scheduled Tasks](#scheduled-tasks)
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
│   ├── history/            # HistoryRetentionService
│   └── email/              # EmailService
├── component/
│   ├── kafka/              # ItemsKafkaListener
│   │   └── filter/         # UploadItemsRecordFilter, DeleteItemsRecordFilter
│   ├── scheduler/          # HistoryRetentionScheduler (ShedLock)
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
│   ├── SchedulerConfig.java
│   └── ...
├── model/
│   ├── entity/
│   │   ├── books/          # BooksEntity
│   │   ├── items/          # ItemsEntity, OrderItemsEntity
│   │   └── revision/       # CustomRevisionEntity (Envers)
│   ├── dto/                # BookDTO, OrderItemsDTO, ItemDTO, ...
│   │   └── mcp/            # VersionedBookDTO, NewItemDTO (MCP tool payloads)
│   ├── lov/                # Channel, Genre, ItemStatus (enums)
│   └── csv/                # CSV models for import/export
├── repository/
│   ├── books/              # IBooksRepository
│   ├── items/              # IItemsRepository, IOrderItemsRepository
│   └── history/            # IRevisionsRepository
├── endpoint/               # SOAP endpoint (PlatformHistoryEndpoint)
├── mcp/                    # MCP tools and resources (BooksMcpTools, ItemsMcpTools, BooksMcpResources)
├── exception/              # Custom exception hierarchy
└── util/                   # Utility classes
```

---

## API Versioning

**Strategy:** Native Spring Framework 7 header-based versioning via `WebMvcConfigurer.configureApiVersioning()`.

All versioned endpoints require the `API-Version` request header. Requests that omit the header receive `400 Bad Request` (`MissingApiVersionException`); requests with a version the application does not support receive `400 Bad Request` (`InvalidApiVersionException`).

### Configuration

```java
// WebMvcConfig.java
configurer.useVersionResolver(new UnversionedPathVersionResolver(this.mcpEndpoint))
    .useRequestHeader(Constants.S_API_VERSION);
```

The resolvers run in order and the first non-null version wins.

### Unversioned endpoints

API versioning applies to every request mapping, the springdoc ones and the router function of the MCP server included: without a version, Swagger UI and Scalar could not load the OpenAPI document, and no MCP client could connect. `UnversionedPathVersionResolver` returns version `1` for these paths, relative to the servlet path `/spring-app`, and `null` for every other path:

- `/v3/api-docs/**` and `/v3/api-docs.yaml/**` (OpenAPI document and Swagger UI configuration)
- `/scalar/**` (Scalar UI)
- `/swagger-ui.html` (redirect to Swagger UI)
- `/mcp` (the MCP server endpoint, from `spring.ai.mcp.server.streamable-http.mcp-endpoint`)

The static Swagger UI files (`/swagger-ui/**`) are served by a resource handler, which API versioning does not cover. The check springdoc does for its own paths is not enough: it ignores Scalar and compares the request path without removing the servlet path.

`UnversionedPathVersionResolver` is not a Spring bean on purpose: Spring Boot adds every `ApiVersionResolver` bean to the versioning configuration, so a bean would also be registered a second time, in an order that `WebMvcConfig` does not control.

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

The security filter chain rejects only invalid tokens. A request without a token reaches the version check first, and `@PreAuthorize` rejects it afterwards. The flow is that of the REST API and of the documentation: the MCP endpoint has its own filter chain, described in [MCP Server security](#mcp-server-security).

```mermaid
flowchart TD
    request(["HTTP request"]) --> filter{"Security filter chain:<br/>bearer token"}
    filter -- invalid --> unauthorizedToken["401 Unauthorized"]
    filter -- "valid or absent" --> docs{"Documentation path?"}
    docs -- yes --> docsHandler["springdoc handler<br/>(version 1, header ignored)"]
    docs -- no --> header{"API-Version header"}
    header -- missing --> missingVersion["400 MissingApiVersionException"]
    header -- unsupported --> invalidVersion["400 InvalidApiVersionException"]
    header -- supported --> preAuthorize{"@PreAuthorize scope check"}
    preAuthorize -- "no token" --> unauthorizedAnonymous["401 Unauthorized"]
    preAuthorize -- "scope missing" --> forbidden["403 Forbidden"]
    preAuthorize -- granted --> controller["Controller method"]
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

### Unauthorized and forbidden responses

`CustomAuthenticationEntryPoint` (401) and `CustomAccessDeniedHandler` (403) write the response themselves:

- the status and the `WWW-Authenticate` header of RFC 6750 come from the Spring Security bearer token handlers. The header carries `error="invalid_token"` for a rejected token, `error="insufficient_scope"` for a missing scope, and `resource_metadata`, the URL of the `/.well-known/oauth-protected-resource` document;
- the JSON body has the format of the other errors: `timestamp`, `category` and `message`.

They do not call `response.sendError`, which forwards the request to the error page: for a multipart request, such as `POST /books/upload`, the error page cannot read the body again and the client received 500 instead of 401.

### Browser token requests

Swagger UI and Scalar request the token from the browser, on the application origin `http://localhost:8888`. Keycloak answers a cross-origin token request only if its origin is in the client's *Web Origins*, otherwise it returns `403 Invalid origin`. For this reason the six `client-id-books-*` and `client-id-items-*` clients list `http://localhost:8888` in *Web Origins*, besides `/*` (the Keycloak origin).

To serve the application from another origin, add that origin to the *Web Origins* of the six clients in the Keycloak console, then run `./dev.sh infra export` (`.\dev.ps1 infra export` on Windows) to write the realm to `collections/keycloak/export/`. `./dev.sh infra down` exports it too, before removing the volumes. Do not change `master-realm.json` by hand while the `keycloak-data` volume exists: Keycloak imports the file only when the realm is not in the volume yet, and the export overwrites the file with the realm from the volume.

---

## MCP Server

**Strategy:** [Spring AI](https://docs.spring.io/spring-ai/reference/api/mcp/mcp-overview.html) 2.1.1 MCP server (`spring-ai-starter-mcp-server-webmvc`) on the Streamable HTTP transport without sessions (`spring.ai.mcp.server.protocol=STATELESS`), at `http://localhost:8888/spring-app/mcp`. The tools are the operations of the REST API, with the same scopes, so an AI assistant such as Claude Code can read and change the books and the orders on behalf of a Keycloak user.

The transport keeps no session: every JSON-RPC request stands alone, so any instance of the application can serve it, as for the REST API. The price is the features that need a session: the server sends no notifications (list changes, progress, logging) and cannot ask the client for sampling or elicitation.

### Tools and resources

The `mcp` package holds the tools (`@McpTool`) and the resource (`@McpResource`). Each method calls the service of the REST API and checks the scope with `@PreAuthorize`:

| Tool | Scope | REST or SOAP equivalent | Notes |
| --- | --- | --- | --- |
| `list_books` | `books:get` | `GET /books` | |
| `get_book` | `books:get` | `GET /books/{id}` | Returns the book and its `version`, the ETag of the REST API |
| `create_book` | `books:save` | `POST /books` | |
| `update_book` | `books:update` | `PUT /books/{id}` | `version` takes the place of `If-Match`; `*` skips the check |
| `delete_book` | `books:delete` | `DELETE /books/{id}` | `version` as in `update_book` |
| `get_book_history` | `books:get` | SOAP `GetBookHistory` | The SOAP endpoint has no scope, the tool asks for `books:get` |
| `import_books_csv` | `books:upload` | `POST /books/upload` | Receives the CSV file as text, see below |
| `list_orders` | `items:get` | `GET /items` | `page` from 0 (default 0), `size` from 1 to 100 (default 20) |
| `create_order` | `items:upload` | `POST /items` | The Kafka listener writes the items later |
| `delete_order_items` | `items:delete` | `DELETE /items` | The Kafka listener deletes the items later |

The resource `books://csv` (`books:download`) returns the same file as `GET /books/download`.

The tools validate their arguments with the constraints of the DTOs (`BookDTO`, `OrderItemsDTO`) and save the books and the orders with the channel `MCP`. The [audit trail](#audit-trail) records them as the other channels, with the client id, the user and the request URI `/spring-app/mcp`.

**Errors.** A tool that throws a runtime exception returns a result with `isError: true` and the message, followed by the message of the root cause: Spring AI repeats the message when the exception has no cause. A missing scope returns `Access Denied` in the same way. The resource answers a missing scope with a JSON-RPC error.

**CSV import.** `import_books_csv` reads the format of `POST /books/upload`, set by the `app-config.csv-metadata.*` properties: a header row with `NAME`, `NUMBER_OF_PAGES`, `PUBLICATION_DATE` and `GENRE`, the columns separated by `;` and every value between `'`. The server instructions (`spring.ai.mcp.server.instructions`) describe this format through placeholders of those properties, so they follow their values. A file in another format reads as empty lines: the tool then returns an error that describes the format, instead of an import of zero books. The resource `books://csv` does not use the same format: see [M10](BACKLOG.md#m10-il-download-csv-non-si-può-ricaricare-con-lupload).

### MCP Server security

`SecurityConfig.mcpSecurityFilterChain` comes before the chain of the REST API (`@Order(Ordered.HIGHEST_PRECEDENCE)`) and matches only the MCP endpoint and the protected resource metadata. It follows the [MCP authorization specification](https://modelcontextprotocol.io/specification/2025-06-18/basic/authorization) with the OAuth 2.0 resource server of Spring Security alone:

- A request without a valid token receives `401` with `WWW-Authenticate: Bearer resource_metadata="http://localhost:8888/.well-known/oauth-protected-resource/spring-app/mcp"`. The header comes from `BearerTokenAuthenticationEntryPoint`, whose resolver of the `resource_metadata` parameter adds the path of the endpoint: by default the parameter points to the metadata of the root of the application, as in the 401 responses of the REST API.
- The `OAuth2ProtectedResourceMetadataFilter` of Spring Security serves the protected resource metadata (RFC 9728), configured with `protectedResourceMetadata(...)`. They name Keycloak and the scopes, so the client knows where to ask for a token, and for which scopes:

  ```json
  {
      "resource": "http://localhost:8888/spring-app/mcp",
      "authorization_servers": ["http://localhost:8080/realms/master"],
      "scopes_supported": ["books:get", "books:save", "...", "items:delete"],
      "resource_name": "Spring Lessons MCP Server",
      "bearer_methods_supported": ["header"],
      "tls_client_certificate_bound_access_tokens": false
  }
  ```

- The chain answers CORS for the origins of `app-config.mcp.allowed-origins`, so a client that runs in a browser, such as MCP Inspector on `http://localhost:6274`, can read the metadata and the `WWW-Authenticate` header, and call the endpoint with the MCP headers (`MCP-Protocol-Version`, `Mcp-Session-Id`, `Last-Event-ID`). CORS rejects with `403` a request from any other origin.
- A request whose `Origin` header is not among those origins receives `403` also when CORS lets it pass. This is the case of DNS rebinding: a page of the attacker whose domain resolves to `127.0.0.1` sends an `Origin` with the same host as the request, so CORS sees a request of the same origin. A rule of `authorizeHttpRequests` denies these requests (`denyAll()`), with the origin check of the CORS configuration. The 403 has no `WWW-Authenticate` header: the `insufficient_scope` error of the default handler would ask the MCP client to authorize again with other scopes, while the tools check the scopes themselves. A request without `Origin`, such as those of Claude Code, passes.
- The JWT decoder is that of the REST API, and the tools check the scopes with `@PreAuthorize`. The chain keeps no session and has no CSRF protection: the token travels in the `Authorization` header, never in a cookie.

The chain builds the matcher of the endpoint with the `PathPatternRequestMatcher.Builder` of Spring Boot, which puts `spring.mvc.servlet.path` in front of the pattern. The matcher of the metadata has no servlet path, because a filter of the chain serves them outside the `DispatcherServlet`.

The flow of an MCP client that connects for the first time:

```mermaid
sequenceDiagram
    autonumber
    participant client as MCP client
    participant app as spring-lessons<br/>/spring-app/mcp
    participant keycloak as Keycloak<br/>realm master
    actor user as User (browser)
    client->>app: POST /spring-app/mcp without a token
    app-->>client: 401, WWW-Authenticate: Bearer resource_metadata=...
    client->>app: GET /.well-known/oauth-protected-resource/spring-app/mcp
    app-->>client: authorization_servers, scopes_supported
    client->>keycloak: GET authorization server metadata
    keycloak-->>client: authorization and token endpoints
    client->>user: open the authorization URL (client-id-mcp, PKCE S256)
    user->>keycloak: log in
    keycloak-->>client: authorization code (redirect to localhost:8090)
    client->>keycloak: POST token request (code + code_verifier)
    keycloak-->>client: access token with the books:* and items:* scopes
    client->>app: POST /spring-app/mcp with Authorization: Bearer
    app-->>client: JSON-RPC result (the tools check the scopes with @PreAuthorize)
```

### Keycloak client for MCP clients

MCP clients log in a user of the realm with the public client `client-id-mcp`, through the authorization code flow with PKCE:

| Setting | Value |
| --- | --- |
| Client authentication | Off (public client) |
| Flows | Standard flow (authorization code) only, with PKCE `S256` required |
| Valid redirect URIs | `http://localhost:8090/*` and `http://127.0.0.1:8090/*` (Claude Code with `--callback-port 8090`), `http://localhost:6274/*` (MCP Inspector) |
| Web origins | `http://localhost:6274` (MCP Inspector requests the token from the browser) |
| Default client scopes | The nine `books:*` and `items:*` scopes, `basic`, `acr`, `profile`, `roles`, `web-origins` |
| Full scope allowed | Off: the token carries no realm role |

The client is in `collections/keycloak/export/master-realm.json`, so a new `keycloak-data` volume has it too. See [Connect an MCP client](SETUP.md#connect-an-mcp-client).

### MCP Server configuration

| Property | Value | Purpose |
| --- | --- | --- |
| `spring.ai.mcp.server.protocol` | `STATELESS` | Streamable HTTP without sessions |
| `spring.ai.mcp.server.streamable-http.mcp-endpoint` | `/mcp` | Endpoint, under `spring.mvc.servlet.path` |
| `spring.ai.mcp.server.name`, `spring.ai.mcp.server.version` | Name and version of the application | `serverInfo` of the `initialize` response |
| `spring.ai.mcp.server.instructions` | | How to use the tools, with the CSV format |
| `app-config.mcp.resource-name` | `Spring Lessons MCP Server` | `resource_name` of the metadata |
| `app-config.mcp.allowed-origins` | `http://localhost:*,http://127.0.0.1:*` | Accepted `Origin` headers |

In the `runtime` profile the environment variables `SPRING_AI_MCP_SERVER_NAME`, `SPRING_AI_MCP_SERVER_PROTOCOL`, `SPRING_AI_MCP_SERVER_STREAMABLE_HTTP_MCP_ENDPOINT`, `APP_CONFIG_MCP_RESOURCE_NAME` and `APP_CONFIG_MCP_ALLOWED_ORIGINS` set them (`collections/compose-app.yaml`).

The starter depends on `spring-boot-starter-web`, which brings Tomcat: `pom.xml` excludes it, because the application runs on Jetty with `spring-boot-starter-webmvc`.

### MCP Server limitations

- **No audience check.** As for the REST API, the application accepts any token of the realm that has the scopes, whatever client requested it. Spring Boot checks the `aud` claim with `spring.security.oauth2.resourceserver.jwt.audiences`, for the REST API too; the clients would then need an audience mapper in Keycloak.
- **Every user gets every scope.** The `books:*` and `items:*` scopes are default client scopes of `client-id-mcp`, so any user of the realm who logs in receives all of them. To restrict them, give the client scopes a role scope mapping in Keycloak.
- **No session features.** See the strategy at the beginning of this section.

---

## Database

**Engine:** PostgreSQL

### Schema Layout

| Schema | Purpose |
| --- | --- |
| `spring_app` | Application tables (books, items, order_items) and the ShedLock lock table (shedlock) |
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

`V11` creates the lock table of ShedLock with the PostgreSQL script of its README, and `V12` adds the indexes used by the history retention job: see [Scheduled Tasks](#scheduled-tasks).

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

The history is kept for 10 days: a scheduled job deletes the older revisions, see [History retention](#history-retention).

### Audited IP address

The IP address of a revision is the address of the connection, `request.getRemoteAddr()`:

- the `X-Forwarded-For` header is ignored, because any client can set it;
- a value that does not match `Constants.S_REGEX_IP_ADDRESS` is stored as `UNKNOWN_IP_ADDRESS`. The pattern accepts an IPv4 or IPv6 address of at most 45 characters, the size of the `ip_address` column, also in square brackets: Jetty writes the IPv6 addresses as `[0:0:0:0:0:0:0:1]`.

Behind a reverse proxy, set `SERVER_REQUEST_HEADER_FORWARDED_STRATEGY=web-server` for the `runtime` profile: Jetty then returns the first address of `X-Forwarded-For`. Configure the proxy to overwrite that header instead of appending to it, otherwise the first address is still the one sent by the client. The local container in `compose-app.yaml` sets `none`, because no proxy is in front of it.

---

## Books Validation

The id of a book comes from the path or from the database, never from the request body: `IBooksMapper` ignores it on create and update, and the OpenAPI schema marks it read-only.

A book is a duplicate of another one with the same name, publication date and number of pages (unique constraint `uk_books_name_pub_date_pages`):

- `POST /books` and `PUT /books/{id}` check it before saving and return 409.
- `POST /books/upload` checks every row of the CSV file against the earlier rows and against the database. The duplicated rows are reported in the CSV validation response (400) with their row number, and nothing is saved.
- Two concurrent requests can both pass the check. The database then rejects the second one, and `BooksRestControllerAdvice` maps the violation of that constraint to 409.

---

## Items Processing

Item uploads and deletions are asynchronous: the REST call validates the request and saves the order, and two Kafka listeners save or delete the items.

### Publishing after the commit

`ItemsService` does not send to Kafka itself. It publishes an `ItemsMessagesEvent` with one message per item, and `ItemsKafkaPublisher` sends the messages to `topic-items` in a `@TransactionalEventListener(phase = AFTER_COMMIT)`:

- a listener never reads an item whose order is not committed yet;
- a rollback sends nothing;
- after the commit the request can no longer fail, so a message that cannot be sent or delivered is logged and the others are still sent.

If the application stops between the commit and the sends, the order stays without its items. Only a transactional outbox would cover that case.

```mermaid
sequenceDiagram
    participant C as Client
    participant R as ItemsRestController
    participant S as ItemsService
    participant DB as PostgreSQL
    participant P as ItemsKafkaPublisher
    participant K as topic-items
    participant L as ItemsKafkaListener
    C->>R: POST /items
    R->>S: upload(order)
    S->>DB: save order
    S->>S: publish ItemsMessagesEvent
    S->>DB: commit
    S->>P: publish(event) after the commit
    P-)K: one message per item
    S-->>R: order with its id
    R-->>C: 200
    K-)L: upload message
    L->>DB: save item
```

### Retries and dead-letter topics

Two listeners read `topic-items`, each in its own consumer group and with a record filter that keeps only its operation. A failed message is retried twice, after 1 and then 2 seconds, and then moved to the dead-letter topic of its listener:

| Listener | Consumer group | Retry topics | Dead-letter topic | Sent to the dead-letter topic at once |
| --- | --- | --- | --- | --- |
| Upload | `upload-items.group` | `topic-items-upload-retry-1000`, `topic-items-upload-retry-2000` | `topic-items-upload-dlt` | `DuplicatedBarcodeException`, `InvalidUUIDException` |
| Delete | `delete-items.group` | `topic-items-delete-retry-1000`, `topic-items-delete-retry-2000` | `topic-items-delete-dlt` | `InvalidUUIDException` |

- The two listeners use different topic suffixes: with the defaults they would share the same retry and dead-letter topics.
- The exceptions in the last column would fail again on every attempt, so they are not retried.
- `ItemsKafkaListener.handleDeadLetter` logs every dead-letter message with its topic and the exception thrown by the listener, read from the `kafka_exception-cause-fqcn` header.

### Deleting items

`DELETE /items` validates the body with the `OnDelete` validation group:

- the order id and every item id are required and must be UUIDs;
- name, price and barcode are not needed;
- an invalid body returns 400 and sends nothing.

The listener looks the item up inside its order, so the id of an item is not enough to delete it from another order. An item that is not in the order is logged and skipped. When the last item of an order is deleted, the order is deleted too.

The endpoint returns 204 although the deletion happens later. 202 would describe it better, but changing it needs a new API version.

---

## Scheduled Tasks

`SchedulerConfig` enables Spring scheduling (`@EnableScheduling`) and [ShedLock](https://github.com/lukas-krecan/ShedLock) (`@EnableSchedulerLock`). Every instance of the application schedules every task: a task annotated with `@SchedulerLock` runs only on the instance that takes its lock, and the other instances skip that run instead of waiting.

The locks are the rows of `spring_app.shedlock`, one for each lock name. `V11` creates the table with the PostgreSQL script of the ShedLock README, in the `spring_app` schema because Flyway runs with `flyway` as its default schema. `JdbcTemplateLockProvider` compares the lock times with the clock of the database (`usingDbTime()`), so the clocks of the instances do not matter, and runs the lock operations in their own transaction of the JPA transaction manager.

Each lock has two durations:

- `lockAtMostFor`: the lock expires after this time even if the instance that holds it dies. It must be longer than the longest run, and shorter than the interval between two runs, so that a dead instance does not make the next run skip;
- `lockAtLeastFor`: the lock lasts at least this long, so that an instance whose clock is a little late does not run the same tick again.

Do not delete the rows of `spring_app.shedlock` by hand: ShedLock remembers the rows it has created and does not create them again until the application restarts.

### History retention

`HistoryRetentionScheduler` deletes the Envers history older than 10 days, every 5 minutes. Its settings are in `app-config.history-retention`:

| Property | Default | Meaning |
| --- | --- | --- |
| `cron` | `0 */5 * * * *` | Spring cron expression, with the seconds; `-` disables the job |
| `max-age` | `10d` | Revisions older than this are deleted |
| `lock-at-most-for` | `4m` | `lockAtMostFor` of the lock `history-retention` |
| `lock-at-least-for` | `1m` | `lockAtLeastFor` of the lock `history-retention` |

The `runtime` profile reads them from `APP_CONFIG_HISTORY_RETENTION_CRON`, `APP_CONFIG_HISTORY_RETENTION_MAX_AGE`, `APP_CONFIG_HISTORY_RETENTION_LOCK_AT_MOST_FOR` and `APP_CONFIG_HISTORY_RETENTION_LOCK_AT_LEAST_FOR`. The tests disable the schedule with `-`, because they run the job themselves, and set `lock-at-least-for` to `0s`, because they run it more than once in a row.

Each run computes the cutoff, the current time minus `max-age`, and `HistoryRetentionService` deletes in one transaction:

1. the rows of `history.books_audit` whose revision is older than the cutoff;
2. the rows of `history.revinfo` older than the cutoff, by `revtstmp`.

The order follows the foreign key from every audit table to `history.revinfo`. When another entity becomes `@Audited`, add the delete of its audit table to `IRevisionsRepository`: otherwise the foreign key makes the job fail, and no history is deleted. `V12` indexes `revinfo.revtstmp` and `books_audit.rev`, so that the deletes do not read the whole tables.

Envers rebuilds an entity at a revision from its audit rows. After a run, the history of an entity starts from its first revision newer than the cutoff, and an entity that has not changed for 10 days has no history left: for such a book, `getBookHistory` of the SOAP endpoint answers `KO` with `No history found for the given book ID`.

The job logs the number of deleted revisions and audit rows. Each run is a trace in Tempo: Spring creates the root span `task historyRetentionScheduler.deleteOldHistory`, and the service adds the `delete-old-history` span with the cutoff (`history.cutoff`) and the number of deleted revisions (`total.revisions`). An instance that skips the run because another one holds the lock creates no span.

---

## Observability

Full three-pillar observability (metrics, traces, logs) via OpenTelemetry, with Grafana as the user interface of all three.

### Architecture

```mermaid
flowchart LR
    app["Spring App<br/>Micrometer Observations<br/>(@Observed, spans)"]
    sdk["OpenTelemetry SDK"]
    otelcol["OTLP Collector"]
    tempo["Tempo"]
    prometheus["Prometheus"]
    loki["Loki"]
    grafana["Grafana"]

    app --> sdk
    sdk -->|"OTLP/HTTP :4318"| otelcol
    otelcol -->|"traces<br/>(OTLP/gRPC)"| tempo
    otelcol -->|"metrics<br/>(scraped from :8889)"| prometheus
    otelcol -->|"logs<br/>(OTLP/HTTP)"| loki
    tempo -->|"span metrics, service graph<br/>(remote write)"| prometheus
    tempo --> grafana
    prometheus --> grafana
    loki --> grafana
```

The application pushes traces, metrics and logs to the collector over OTLP. Prometheus scrapes the collector's Prometheus exporter (`otelcol:8889`) and Mailpit; it does not scrape the application. The `/actuator/prometheus` endpoint is still exposed on the management port for manual inspection.

Tempo 3 runs as a single binary (`-target=all`), configured in `collections/tempo/tempo.yaml`. It keeps the traces in the container under `/var/tempo`, as Loki keeps the logs under `/tmp/loki`, so both are lost when their containers are removed. Its metrics generator derives two groups of metrics from the spans and writes them to Prometheus, which accepts them because it runs with `--web.enable-remote-write-receiver`:

- the span metrics, `traces_spanmetrics_calls_total` and `traces_spanmetrics_latency_*`, with the rate, the errors and the latency of each span name. Prometheus keeps their trace ids as exemplars, because it runs with `--enable-feature=exemplar-storage`;
- the service graph, `traces_service_graph_*`, with the calls between the services.

Tempo has no user interface: Grafana searches the traces in Explore, with TraceQL, and in Traces Drilldown, without writing queries.

### Links between traces, logs and metrics

The Grafana datasources in `collections/grafana/provisioning/datasources/` link the three signals:

| From | To | How |
| --- | --- | --- |
| A span in the trace view | Its logs | `tracesToLogsV2` of the Tempo datasource runs `{service_name="<service.name>"} \| trace_id="<trace id>"` on Loki |
| A log line | Its trace | The `TraceID` derived field of the Loki datasource opens the trace from the `trace_id` structured metadata of the line |
| A span in the trace view | Its metrics | `tracesToMetrics` of the Tempo datasource opens the rate, the errors and the p95 latency of the span metrics |
| An exemplar in a chart of the span metrics | Its trace | `exemplarTraceIdDestinations` of the Prometheus datasource opens the trace from the `traceID` label of the exemplar |
| The Service Graph query of Explore | The service graph | `serviceMap` of the Tempo datasource reads the service graph metrics from Prometheus |

The links rely on the way Loki receives the logs over OTLP: it stores the `trace_id` and `span_id` of each line as structured metadata (`allow_structured_metadata: true` in `collections/loki/local-config.yaml`), not as labels. The `service.name` resource attribute, `spring-lessons`, becomes the `service_name` label in Loki and the `service` label of the span metrics.

Tempo search results and exemplars drop the leading zeros of a trace id, while Loki keeps all 32 characters. The links of Grafana already use 32 characters; when you search Loki by hand, add the zeros back.

### Log levels

`src/main/resources/logback-spring.xml` reads the level of each logger from an environment variable, and falls back to a default when the variable is not set, as in a local run. `collections/compose-app.yaml` sets every variable for the container. To change a level there, edit its value and run `./dev.sh app up`, which recreates the container. The tests use the fixed levels of `src/test/resources/logback-spring.xml`.

| Logger | Variable | Local default | Container |
| --- | --- | --- | --- |
| root | `LOG_LEVEL_ROOT` | ERROR | ERROR |
| `com.personal.springlessons` | `LOG_LEVEL_COM_PERSONAL_SPRINGLESSONS` | TRACE | TRACE |
| `org.springframework` | `LOG_LEVEL_ORG_SPRINGFRAMEWORK` | INFO | INFO |
| `org.springframework.ai` (Spring AI) | `LOG_LEVEL_ORG_SPRINGFRAMEWORK_AI` | INFO | INFO |
| `io.modelcontextprotocol` (MCP Java SDK, brought by Spring AI) | `LOG_LEVEL_IO_MODELCONTEXTPROTOCOL` | INFO | ERROR |
| `net.javacrumbs.shedlock` (ShedLock) | `LOG_LEVEL_NET_JAVACRUMBS_SHEDLOCK` | INFO | ERROR |
| `org.eclipse` | `LOG_LEVEL_ORG_ECLIPSE` | INFO | ERROR |
| `io.micrometer` | `LOG_LEVEL_IO_MICROMETER` | INFO | ERROR |
| `io.opentelemetry` | `LOG_LEVEL_IO_OPENTELEMETRY` | INFO | ERROR |
| `org.flywaydb` | `LOG_LEVEL_ORG_FLYWAYDB` | INFO | ERROR |
| `org.hibernate` | `LOG_LEVEL_ORG_HIBERNATE` | INFO | ERROR |
| `org.apache` | `LOG_LEVEL_ORG_APACHE` | INFO | ERROR |

---

[← Back to README](../README.md)
