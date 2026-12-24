#!/usr/bin/env bash
# Starts or stops the local infrastructure together with the application container.
set -euo pipefail

# shellcheck source=scripts/unix/lib/common.sh
. "$(dirname "${BASH_SOURCE[0]}")/lib/common.sh"

usage() {
    cat <<'EOF'
Usage: ./dev.sh app <action>

Actions:
  up    Package the JAR without the tests, rebuild the application image and start it with the infrastructure
  stop  Stop the application container and the infrastructure
EOF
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
            require_commands mvn
            require_podman_compose
            maven clean package -DskipTests=true
            compose_all up --build --force-recreate --remove-orphans --detach
            log_info "The application starts on http://localhost:8888/spring-app"
            ;;
        stop)
            no_more_args "$@"
            require_podman_compose
            compose_all stop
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
