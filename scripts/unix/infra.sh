#!/usr/bin/env bash
# Starts, stops and removes the local infrastructure of the project with Podman Compose.
set -euo pipefail

# shellcheck source=scripts/unix/lib/common.sh
. "$(dirname "${BASH_SOURCE[0]}")/lib/common.sh"

COMPOSE_KEYCLOAK_EXPORT_FILE="./collections/compose-keycloak-export.yaml"
KEYCLOAK_VOLUME="${PROJECT_NAME}_keycloak-data"
HEALTH_CHECKED_SERVICES="springdb kafka keycloak"
HEALTH_TIMEOUT_SECONDS=300

usage() {
    cat <<'EOF'
Usage: ./dev.sh infra <action>

Actions:
  up                    Start the containers and wait until springdb, kafka and keycloak are healthy
  stop                  Stop the containers and keep their data
  down [--skip-export]  Export the Keycloak realm, then remove the containers, the network and the volumes
  export                Export the Keycloak realm to collections/keycloak/export
  status                List the containers of the project
EOF
}

# Exports the realm from the Keycloak volume. Keycloak must not run while its data is read.
export_realm() {
    compose --file "$COMPOSE_KEYCLOAK_EXPORT_FILE" run --rm keycloak-export
}

infra_up() {
    compose_env up --force-recreate --remove-orphans --detach
    # shellcheck disable=SC2086 # the list of services must be split into words
    wait_for_healthy "$HEALTH_TIMEOUT_SECONDS" $HEALTH_CHECKED_SERVICES
    log_info "The local infrastructure is ready"
}

infra_down() {
    local skip_export=false
    if [ "$#" -gt 0 ] && [ "$1" = "--skip-export" ]; then
        skip_export=true
        shift
    fi
    no_more_args "$@"
    require_podman_compose
    compose_all stop
    if [ "$skip_export" = true ]; then
        log_info "Keycloak realm export skipped"
    elif podman volume exists "$KEYCLOAK_VOLUME"; then
        export_realm
    else
        log_info "Keycloak volume not found: nothing to export"
    fi
    compose_all down --volumes --remove-orphans
    log_info "The local infrastructure is removed"
}

infra_export() {
    local keycloak_container was_running
    keycloak_container="$(container_name keycloak)"
    if ! podman volume exists "$KEYCLOAK_VOLUME"; then
        fail "Keycloak volume not found: start the infrastructure first with ./dev.sh infra up"
    fi
    was_running="$(podman inspect --format '{{.State.Running}}' "$keycloak_container" 2>/dev/null || true)"
    if [ "$was_running" = true ]; then
        compose_env stop keycloak
    fi
    export_realm
    if [ "$was_running" = true ]; then
        compose_env start keycloak
    fi
    log_info "Keycloak realm exported to collections/keycloak/export"
}

main() {
    local action="${1:-}"
    if [ "$#" -gt 0 ]; then
        shift
    fi
    case "$action" in
        help | -h | --help)
            usage
            ;;
        up)
            no_more_args "$@"
            require_podman_compose
            infra_up
            ;;
        stop)
            no_more_args "$@"
            require_podman_compose
            compose_all stop
            ;;
        down)
            infra_down "$@"
            ;;
        export)
            no_more_args "$@"
            require_podman_compose
            infra_export
            ;;
        status)
            no_more_args "$@"
            require_podman_compose
            compose_all ps
            ;;
        "")
            usage_error "Missing action"
            ;;
        *)
            usage_error "Unknown action: $action"
            ;;
    esac
}

main "$@"
