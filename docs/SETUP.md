# Setup & Requirements — Spring Lessons

- [Build Requirements](#build-requirements)
- [Local Environment Requirements](#local-environment-requirements)
- [Local Environment](#local-environment)
- [VS Code Tasks Reference](#vs-code-tasks-reference)

---

## Build Requirements

| Tool | Minimum version |
| --- | --- |
| JDK | 25 |
| Maven | 3.9.0 |

The Maven Enforcer Plugin checks both versions in the `validate` phase, so an older JDK or Maven stops the build with an explicit message instead of compilation errors.

### Test coverage

`mvn verify` fails if JaCoCo measures less than 95% of lines or 80% of branches covered. The integration tests need the local infrastructure running, so start it before building. The report is written to `target/site/jacoco/index.html`.

## Local Environment Requirements

| Tool | Used for |
| --- | --- |
| Podman, with the `podman compose` command | Containers of the local infrastructure and of the application |
| podman-compose | Provider that runs the `podman compose` commands |
| pre-commit | Git hooks: formatting, linting and Conventional Commits messages |
| Node.js | The markdownlint pre-commit hook |

This setup was verified with Podman 6.2.0, podman-compose 1.6.0, pre-commit 4.3.0 and Node.js 26.

### Install the tools

- **Podman:** use the installer for your operating system from <https://podman.io/docs/installation>. On macOS and Windows, also create and start the Podman virtual machine with `podman machine init` and `podman machine start`.
- **podman-compose and pre-commit:** they are Python tools. Install them with [pipx](https://pipx.pypa.io), which puts each tool in its own environment and its command on the `PATH`, instead of a global `pip install`:

  ```bash
  pipx install podman-compose
  pipx install pre-commit
  pipx ensurepath
  ```

- **Node.js:** use the installer from <https://nodejs.org> or a version manager such as nvm. The pre-commit configuration sets `node: system` in `default_language_version`, so the markdownlint hook runs with the `node` found on the `PATH` instead of downloading its own copy.

Then install the Git hooks from the repository root. The configuration sets `default_install_hook_types`, so this installs both the `pre-commit` hook and the `commit-msg` hook that checks commit messages:

```bash
pre-commit install
```

### Use podman-compose as the compose provider

`podman compose` runs an external compose provider. When none is configured, Podman tries `docker-compose` first and uses it whenever it is installed, even if podman-compose is on the `PATH`. The project commands need podman-compose: with docker-compose they fail with `unknown flag: --project`.

Set the provider in your user `containers.conf`, which is `~/.config/containers/containers.conf` on Linux and macOS and `%APPDATA%\containers\containers.conf` on Windows. If the file already has an `[engine]` section, add the key to that section instead of repeating it.

```toml
[engine]
compose_providers = ["podman-compose"]
```

The setting applies to the terminal, the VS Code tasks and the pre-commit hooks. As an alternative, export `PODMAN_COMPOSE_PROVIDER=podman-compose`, which applies only to the shells and applications that inherit the variable.

To check the provider, run `podman compose version`: the first line of the output names it, as in `Executing external compose provider ".../podman-compose"`.

## Local Environment

### Application endpoints

| Service | URL |
| --- | --- |
| Keycloak | <http://localhost:8080> |
| Jaeger UI | <http://localhost:16686/search> |
| Prometheus | <http://localhost:9090> |
| Grafana | <http://localhost:3000> |
| Mailpit UI | <http://localhost:8025> |
| Wiremock admin | <http://localhost:9998/__admin/> |
| Application base | <http://localhost:8888/spring-app> |
| Swagger UI | <http://localhost:8888/spring-app/swagger-ui/index.html> |
| Scalar UI | <http://localhost:8888/spring-app/scalar> |
| Actuator | <http://localhost:8889/actuator> |
| Database | <jdbc:postgresql://localhost:5432/spring> |
| Kafka broker | <localhost:29092> |

## VS Code Tasks Reference

Tasks are defined in `.vscode/tasks.json`.

### Lifecycle tasks

| Task | Description |
| --- | --- |
| `start-podman-env` | Clean up, start containers, compile sources |
| `stop-podman-env` | Stop containers, remove volumes, export Keycloak realm |
| `test-application` | Full test cycle (clean env → start → package + test) |
| `cleanup-env` | Full Podman cleanup (containers, images, volumes, system prune) |

### Build tasks

| Task | Description/Command |
| --- | --- |
| `compile-source-code` | `mvn clean compile` |
| `mvn-clean` | `mvn clean` |
| `mvn-compile` | `mvn compile` |
| `mvn-package` | `mvn package` (with tests) |
| `mvn-package-skip-tests` | `mvn package -DskipTests=true` |
| `mvn-test` | `mvn test` |
| `mvn-spotless-apply` | Apply Google Java code formatting |
| `podman-build-image` | Build the container image |

### Container tasks

| Task | Description |
| --- | --- |
| `podman-compose-env-up` | Start environment services |
| `podman-compose-env-stop` | Stop environment services |
| `podman-compose-app-up` | Package the JAR, rebuild the app image and start environment + app container |
| `podman-compose-app-stop` | Stop environment + app container |

### Utility tasks

| Task | Description |
| --- | --- |
| `mvn-dependencies-tree` | Output dependency tree to `logs/maven-dependency-tree.log` |
| `mvn-display-dependency-updates` | Output available dependency updates to `logs/` |
| `mvn-display-plugin-updates` | Output available plugin updates to `logs/` |
| `pre-commit-autoupdate` | Update pre-commit hook versions |
| `pre-commit-run-all-files` | Run all pre-commit checks on every file |
| `podman-compose-keycloak-export` | Export Keycloak realm configuration |

---

### API Versioning

All application API endpoints (`/books`, `/items`) require the `API-Version` header:

```http
API-Version: 1
```

Requests that omit this header receive `400 Bad Request`. Actuator endpoints (`/actuator/**`) and the API documentation (Swagger UI, Scalar and the OpenAPI document under `/v3/api-docs`) do not require the header: see [Documentation endpoints](ARCHITECTURE.md#documentation-endpoints).

To call the API from Swagger UI (*Try it out*) or Scalar, select `1` for the `API-Version` header: the OpenAPI document lists it as optional, but the API rejects requests without it. To get a token, use *Authorize* with one of the `client-id-books-*` or `client-id-items-*` clients (see [Browser token requests](ARCHITECTURE.md#browser-token-requests)).

---

[← Back to README](../README.md)
