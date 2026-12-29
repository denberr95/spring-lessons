# Setup & Requirements — Spring Lessons

- [Build Requirements](#build-requirements)
- [Local Environment Requirements](#local-environment-requirements)
- [Local Environment](#local-environment)
- [Development Scripts](#development-scripts)
- [Run and Debug from an IDE](#run-and-debug-from-an-ide)

---

## Build Requirements

| Tool | Minimum version |
| --- | --- |
| JDK | 25 |
| Maven | 3.9.0 |

The Maven Enforcer Plugin checks both versions in the `validate` phase, so an older JDK or Maven stops the build with an explicit message instead of compilation errors.

### Test coverage

`./dev.sh verify` (`mvn clean verify`) fails if JaCoCo measures less than 95% of lines or 80% of branches covered. The integration tests need the local infrastructure running, so start it before building. The report is written to `target/site/jacoco/index.html`.

## Local Environment Requirements

| Tool | Used for |
| --- | --- |
| Podman, with the `podman compose` command | Containers of the local infrastructure and of the application |
| A compose provider: docker-compose or podman-compose | Runs the `podman compose` commands, see [Compose provider](#compose-provider) |
| pre-commit, running on Python 3.10 or later | Git hooks: formatting, linting and Conventional Commits messages |
| Node.js | The markdownlint pre-commit hook |
| Bash 3.2 or later (Linux, macOS), Windows PowerShell 5.1 or PowerShell 7 (Windows) | The [development scripts](#development-scripts) |

This setup was verified with Podman 6.2.0, Docker Compose 5.8.1, podman-compose 1.6.0, pre-commit 4.7.0 on Python 3.12 and Node.js 26.

### Install the tools

- **Podman:** use the installer for your operating system from <https://podman.io/docs/installation>. On macOS and Windows, also create and start the Podman virtual machine with `podman machine init` and `podman machine start`.
- **Compose provider:** `podman compose` needs docker-compose or podman-compose. If you already have one of them, for example docker-compose installed by Podman Desktop or Docker, there is nothing to install. Otherwise install podman-compose with [pipx](https://pipx.pypa.io), as below for pre-commit.
- **pre-commit:** it is a Python tool, and it must run on Python 3.10 or later. pre-commit installs the Python hooks, such as yamllint and sqlfluff, with its own Python, and their current versions need 3.10. The `python3` of macOS, from the Xcode Command Line Tools, is 3.9 and cannot be upgraded, so do not install pre-commit with it. Install pre-commit in its own environment, with its command on the `PATH`, with [uv](https://docs.astral.sh/uv/), which also downloads the Python it needs:

  ```bash
  uv tool install pre-commit --python 3.12
  uv tool update-shell
  ```

  or with [pipx](https://pipx.pypa.io), using a Python 3.10 or later that is already installed:

  ```bash
  pipx install --python python3.12 pre-commit
  pipx ensurepath
  ```

  On Linux and macOS, `head -1 "$(command -v pre-commit)"` shows the Python that runs pre-commit. If you change it, run `pre-commit clean` to remove the hook environments created with the previous one.

- **PowerShell (Windows only):** Windows PowerShell 5.1 comes with Windows, and PowerShell 7 works as well. If the execution policy blocks local scripts, allow them once for your user with `Set-ExecutionPolicy -Scope CurrentUser RemoteSigned`, or run a single command with `powershell -ExecutionPolicy Bypass -File .\dev.ps1 help`.
- **Node.js:** use the installer from <https://nodejs.org> or a version manager such as nvm. The pre-commit configuration sets `node: system` in `default_language_version`, so the markdownlint hook runs with the `node` found on the `PATH` instead of downloading its own copy.

Then install the Git hooks from the repository root. The configuration sets `default_install_hook_types`, so this installs both the `pre-commit` hook and the `commit-msg` hook that checks commit messages:

```bash
./dev.sh hooks install
```

On Windows run `.\dev.ps1 hooks install`. Both run `pre-commit install`.

### Compose provider

`podman compose` runs an external compose provider. Podman uses the provider set in `PODMAN_COMPOSE_PROVIDER` or in `compose_providers` of `containers.conf`; otherwise it tries docker-compose first, then podman-compose. The first line of `podman compose version` names the provider, as in `Executing external compose provider "/usr/local/bin/docker-compose"`.

The development scripts and the pre-commit hooks work with both providers, so no configuration is needed. The scripts stop with a link to this section only when `podman compose` does not work, for example because no provider is installed.

The two providers name the containers differently, for example `spring-lessons-keycloak-1` with docker-compose and `spring-lessons_keycloak_1` with podman-compose, and neither manages the containers and the network created by the other. If you change provider, first remove the containers with the previous one, for example with `./dev.sh infra down`. The `keycloak-data` volume has the same name with both providers.

## Local Environment

### Application endpoints

| Service | URL |
| --- | --- |
| Keycloak | <http://localhost:8080> |
| Tempo API | <http://localhost:3200> |
| Prometheus | <http://localhost:9090> |
| Grafana | <http://localhost:3000> |
| Grafana Traces Drilldown | <http://localhost:3000/a/grafana-exploretraces-app/explore> |
| Mailpit UI | <http://localhost:8025> |
| Wiremock admin | <http://localhost:9998/__admin/> |
| Application base | <http://localhost:8888/spring-app> |
| Swagger UI | <http://localhost:8888/spring-app/swagger-ui/index.html> |
| Scalar UI | <http://localhost:8888/spring-app/scalar> |
| MCP server | <http://localhost:8888/spring-app/mcp> |
| Actuator | <http://localhost:8889/actuator> |
| Database | <jdbc:postgresql://localhost:5432/spring> |
| Kafka broker | <localhost:29092> |

Grafana opens without a login. Tempo has no user interface: search the traces in Grafana, in Explore with the Tempo datasource or in Traces Drilldown. A trace links to its logs and its metrics, and a log line links to its trace, as described in [Observability](ARCHITECTURE.md#observability).

## Development Scripts

The repository has one entry point for each operating system, with the same commands, arguments, messages and exit codes:

- `./dev.sh` on Linux and macOS, for Bash 3.2 or later;
- `.\dev.ps1` on Windows, for Windows PowerShell 5.1 or PowerShell 7.

Each command runs a script of its system, which you can also run directly: for example `./dev.sh infra up` runs `scripts/unix/infra.sh up`, and `.\dev.ps1 infra up` runs `scripts\win\infra.ps1 up`.

```text
dev.sh      entry point for Linux and macOS
dev.ps1     entry point for Windows
scripts/
  unix/     one Bash script for each command, shared helpers in lib/common.sh
  win/      one PowerShell script for each command, shared helpers in lib/common.ps1
```

The scripts work from any folder, because they move to the project root first. They print each command before running it and stop at the first command that fails, with its exit code. Exit code `2` means wrong arguments. Run `./dev.sh help` for the list of commands and `./dev.sh <command> help` for the details of one.

A typical session:

```bash
./dev.sh infra up     # start the local infrastructure and wait for the health checks
./dev.sh debug        # run the application with the debugger on port 5005
./dev.sh infra down   # export the Keycloak realm, then remove containers, network and volumes
```

### Local infrastructure commands

| Command | Description |
| --- | --- |
| `infra up` | Start the containers of `compose-env.yaml` and wait, for 5 minutes at most, until `springdb`, `kafka` and `keycloak` are healthy |
| `infra stop` | Stop the containers and keep them with their data |
| `infra down [--skip-export]` | Export the Keycloak realm, then remove the containers, the network and the volumes of the project. With `--skip-export` there is no export |
| `infra export` | Export the Keycloak realm to `collections/keycloak/export/`. Keycloak stops during the export and starts again afterwards |
| `infra status` | List the containers of the project |

The scripts remove only the containers, the network and the volumes of the `spring-lessons` Compose project: the containers, images and volumes of other projects stay untouched.

### Application commands

| Command | Description |
| --- | --- |
| `run` | Run the application from the sources (`mvn spring-boot:run`) |
| `debug [port]` | Run the application with the debugger listening on `localhost:5005`, or on the given port |
| `test [maven arguments]` | Run the tests (`mvn test`). The arguments go to Maven, for example `-Dtest=BooksRestControllerTest` |
| `verify [maven arguments]` | Clean build with every test and the coverage check (`mvn clean verify`) |
| `build [--skip-tests]` | Clean build of `bin/app.jar`, with or without the tests |
| `image` | Package the JAR without the tests and build the `spring-lessons:latest` image, with the JRE tag of `IMAGE_JRE` in `collections/.env` |
| `app up` | Package the JAR without the tests, rebuild the application image and start it together with the infrastructure |
| `app stop` | Stop the application container and the infrastructure |

`run`, `debug`, `test`, `verify` and `build` print a warning when no container of the project is running, because the application and the integration tests need the infrastructure.

### Maintenance commands

| Command | Description |
| --- | --- |
| `deps tree` | Write the dependency tree to `logs/maven-dependency-tree.log` |
| `deps updates` | Write the available dependency updates to `logs/maven-dependency-updates.log` |
| `deps plugins` | Write the available plugin updates to `logs/maven-plugin-updates.log` |
| `format` | Apply the Google Java Style with Spotless (`mvn spotless:apply`) |
| `hooks install` | Install the Git hooks (`pre-commit install`) |
| `hooks run` | Run every hook on every file (`pre-commit run --all-files`) |
| `hooks update` | Update the hook revisions (`pre-commit autoupdate`) |
| `clean` | Remove `bin/`, `logs/` and `target/` |

### Differences between the Bash and PowerShell versions

- PowerShell splits an unquoted argument at the first dot after a dash, so quote the Maven properties that contain a dot: `.\dev.ps1 test '-Dsurefire.failIfNoSpecifiedTests=false'`. Bash needs no quotes.
- The messages name the entry point of the system, `./dev.sh` or `.\dev.ps1`, and `clean` prints `rm -rf` or `Remove-Item`.
- The `deps` reports are UTF-8 in both versions, with the line endings of the system.

## Run and Debug from an IDE

The application needs no IDE-specific setup, so any IDE that imports Maven projects, such as IntelliJ IDEA, Eclipse or VS Code, can run it, debug it and run its tests:

- `application.properties` imports `collections/.env` (`spring.config.import=optional:file:./collections/.env[.properties]`), so the credentials of the local services need no environment variables. An environment variable with the same name still takes precedence over the file.
- No Spring profile is needed: the `default` profile works on Linux, macOS and Windows. The application keeps its local files in `spring-lessons/fs` under the temporary folder of the system (`java.io.tmpdir`), and the tests in `spring-lessons/test/fs`.
- The path of `collections/.env` is relative, so the working directory must be the project root. It is the default for the run configurations and the tests of the IDEs, and for the Maven commands.

Start the local infrastructure with `./dev.sh infra up`, then choose one of these ways:

1. **Run or debug from the IDE.** Run or debug the main class `com.personal.springlessons.SpringLessonsApplication`, or a test class. In VS Code use the *Run Spring Lessons* configuration of `.vscode/launch.json`.
2. **Attach the IDE to the application.** Run `./dev.sh debug`, or `./dev.sh debug <port>`, then attach the debugger to `localhost:5005`:
   - IntelliJ IDEA: a *Remote JVM Debug* run configuration;
   - Eclipse: a *Remote Java Application* debug configuration;
   - VS Code: the *Attach to Spring Lessons (port 5005)* configuration of `.vscode/launch.json`.

The debugger listens on `localhost` only, so other machines cannot connect to it. When you finish, stop the infrastructure with `./dev.sh infra stop`, or remove it with `./dev.sh infra down`.

---

### API Versioning

All application API endpoints (`/books`, `/items`) require the `API-Version` header:

```http
API-Version: 1
```

Requests that omit this header receive `400 Bad Request`. Actuator endpoints (`/actuator/**`), the API documentation (Swagger UI, Scalar and the OpenAPI document under `/v3/api-docs`) and the MCP server endpoint (`/mcp`) do not require the header: see [Unversioned endpoints](ARCHITECTURE.md#unversioned-endpoints).

To call the API from Swagger UI (*Try it out*) or Scalar, select `1` for the `API-Version` header: the OpenAPI document lists it as optional, but the API rejects requests without it. To get a token, use *Authorize* with one of the `client-id-books-*` or `client-id-items-*` clients (see [Browser token requests](ARCHITECTURE.md#browser-token-requests)).

---

## Connect an MCP client

The application is also an MCP server, at `http://localhost:8888/spring-app/mcp`: its tools manage the books and the orders with the scopes of the REST API (see [MCP Server](ARCHITECTURE.md#mcp-server)). The client logs in a user of the Keycloak realm `master` through the public client `client-id-mcp`, so start the infrastructure and the application first.

### Claude Code

Register the server, then authenticate from Claude Code:

```bash
claude mcp add --transport http --client-id client-id-mcp --callback-port 8090 spring-lessons http://localhost:8888/spring-app/mcp
```

1. Run `/mcp` in Claude Code, select `spring-lessons` and choose *Authenticate*.
2. The browser opens the Keycloak login page: log in with a user of the `master` realm.
3. Keycloak redirects the browser to Claude Code on port `8090`, the port in the redirect URIs of `client-id-mcp`, and Claude Code exchanges the code for the token.

Claude Code then lists the tools of `spring-lessons` and calls them with the token.

### MCP Inspector

[MCP Inspector](https://github.com/modelcontextprotocol/inspector) runs in the browser on `http://localhost:6274`, an origin that the MCP server (CORS) and `client-id-mcp` (*Web Origins*) accept:

```bash
npx @modelcontextprotocol/inspector
```

Choose the *Streamable HTTP* transport and the URL `http://localhost:8888/spring-app/mcp`, enter `client-id-mcp` as the OAuth client ID, then connect and log in on the Keycloak page.

---

[← Back to README](../README.md)
