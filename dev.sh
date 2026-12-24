#!/usr/bin/env bash
# Entry point of the development commands on Linux and macOS. Run ./dev.sh help for the list.
# Each command runs a script under scripts/unix/, which you can also run directly.
set -euo pipefail

SCRIPTS_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/scripts/unix"

usage() {
    cat <<'EOF'
Usage: ./dev.sh <command> [arguments]

Local infrastructure:
  infra up                    Start the containers and wait until they are healthy
  infra stop                  Stop the containers and keep their data
  infra down [--skip-export]  Export the Keycloak realm, then remove the containers, the network and the volumes
  infra export                Export the Keycloak realm to collections/keycloak/export
  infra status                List the containers of the project

Application:
  run                         Run the application from the sources
  debug [port]                Run it with the debugger listening on localhost:port (default 5005)
  test [maven arguments]      Run the tests, for example: ./dev.sh test -Dtest=BooksRestControllerTest
  verify [maven arguments]    Run a clean build with every test and the coverage check
  build [--skip-tests]        Package the JAR into bin/
  image                       Build the spring-lessons:latest container image
  app up | app stop           Start or stop the application container with the infrastructure

Maintenance:
  deps tree|updates|plugins   Write a Maven dependency report to logs/
  format                      Apply the Google Java Style with Spotless
  hooks install|run|update    Install, run or update the pre-commit hooks
  clean                       Remove bin/, logs/ and target/
  help                        Show this help

Run ./dev.sh <command> help for the details of a command.
EOF
}

main() {
    local command_name="${1:-}"
    if [ "$#" -gt 0 ]; then
        shift
    fi
    case "$command_name" in
        infra | run | test | verify | build | image | app | deps | format | hooks | clean)
            exec bash "$SCRIPTS_DIR/$command_name.sh" "$@"
            ;;
        debug)
            exec bash "$SCRIPTS_DIR/run.sh" --debug "$@"
            ;;
        help | -h | --help)
            usage
            ;;
        "")
            printf '[ERROR] %s\n' "Missing command" >&2
            usage >&2
            exit 2
            ;;
        *)
            printf '[ERROR] %s\n' "Unknown command: $command_name. Run ./dev.sh help for the list of commands." >&2
            exit 2
            ;;
    esac
}

main "$@"
