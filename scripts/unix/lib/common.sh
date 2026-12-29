# shellcheck shell=bash
# Shared settings and helpers of the development scripts.
# Source this file from a script under scripts/unix/: do not run it.
# Sourcing it moves the current directory to the project root.

PROJECT_NAME="spring-lessons"
ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../.." && pwd)"
ENV_FILE="./collections/.env"
COMPOSE_ENV_FILE="./collections/compose-env.yaml"
COMPOSE_APP_FILE="./collections/compose-app.yaml"
SETUP_GUIDE="docs/SETUP.md"
COMPOSE_PROVIDER_GUIDE="$SETUP_GUIDE#compose-provider"

cd "$ROOT_DIR" || exit 1

log_info() {
    printf '[INFO] %s\n' "$*"
}

log_warn() {
    printf '[WARN] %s\n' "$*" >&2
}

log_error() {
    printf '[ERROR] %s\n' "$*" >&2
}

# Prints the message and stops the script with exit code 1.
fail() {
    log_error "$*"
    exit 1
}

# Prints the message and the usage of the calling script, then stops with exit code 2.
# The calling script must define a usage function.
usage_error() {
    log_error "$*"
    usage >&2
    exit 2
}

# Stops with a usage error when it receives any argument: call it with the arguments left.
no_more_args() {
    if [ "$#" -gt 0 ]; then
        usage_error "Unexpected argument: $1"
    fi
}

# Prints the command, then runs it. With set -e a failure stops the script with its exit code.
run_command() {
    printf '[INFO] $ %s\n' "$*"
    "$@"
}

require_commands() {
    local name
    for name in "$@"; do
        if ! command -v "$name" >/dev/null 2>&1; then
            fail "Command not found: $name. See $SETUP_GUIDE for the requirements."
        fi
    done
}

require_env_file() {
    if [ ! -f "$ENV_FILE" ]; then
        fail "File not found: $ENV_FILE. The local infrastructure reads its settings from it."
    fi
}

# Checks that podman compose works: it runs a compose provider, such as docker-compose or podman-compose.
require_podman_compose() {
    local output
    require_commands podman
    require_env_file
    if ! output="$(podman compose version 2>&1)"; then
        printf '%s\n' "$output" >&2
        fail "podman compose does not work: it needs a compose provider. See $COMPOSE_PROVIDER_GUIDE."
    fi
}

maven() {
    run_command mvn --file pom.xml --settings settings.xml "$@"
}

compose() {
    run_command podman compose --project-name "$PROJECT_NAME" --env-file "$ENV_FILE" "$@"
}

# Compose commands on the infrastructure services only.
compose_env() {
    compose --file "$COMPOSE_ENV_FILE" "$@"
}

# Compose commands on the infrastructure services and the application container.
compose_all() {
    compose --file "$COMPOSE_ENV_FILE" --file "$COMPOSE_APP_FILE" "$@"
}

# Name of the container of a service of the project, empty when it does not exist. The providers name
# the containers differently, but both set these labels.
container_name() {
    podman ps --all --format '{{.Names}}' --filter "label=com.docker.compose.project=$PROJECT_NAME" \
        --filter "label=com.docker.compose.service=$1" 2>/dev/null | head -n 1 || true
}

# Prints the value of a key of collections/.env.
env_value() {
    local line
    line="$(grep "^$1=" "$ENV_FILE" | tail -n 1 || true)"
    if [ -z "$line" ]; then
        fail "Key not found in $ENV_FILE: $1"
    fi
    printf '%s' "${line#*=}"
}

# Waits until every service reports a healthy status, for at most the given number of seconds.
wait_for_healthy() {
    local timeout_seconds="$1"
    local deadline service container status
    shift
    deadline=$((SECONDS + timeout_seconds))
    for service in "$@"; do
        log_info "Waiting for $service to become healthy"
        while true; do
            container="$(container_name "$service")"
            status=""
            if [ -n "$container" ]; then
                status="$(podman inspect --format '{{.State.Health.Status}}' "$container" 2>/dev/null || true)"
            fi
            case "$status" in
                healthy)
                    log_info "$service is healthy"
                    break
                    ;;
                unhealthy)
                    fail "$service is unhealthy. Read its logs with: podman logs $container"
                    ;;
            esac
            if [ "$SECONDS" -ge "$deadline" ]; then
                if [ -z "$container" ]; then
                    fail "$service has no container after ${timeout_seconds}s"
                fi
                fail "$service is not healthy after ${timeout_seconds}s. Read its logs with: podman logs $container"
            fi
            sleep 3
        done
    done
}

# Warns when no container of the project is running: the application needs the infrastructure.
warn_if_infra_down() {
    local running
    if ! command -v podman >/dev/null 2>&1; then
        return 0
    fi
    running="$(podman ps --quiet --filter "label=com.docker.compose.project=$PROJECT_NAME" --filter status=running 2>/dev/null || true)"
    if [ -z "$running" ]; then
        log_warn "The local infrastructure is not running: start it with ./dev.sh infra up"
    fi
}
