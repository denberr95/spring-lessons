#!/usr/bin/env bash
# Runs the application from the sources with the Spring Boot Maven plugin, optionally with the debugger.
set -euo pipefail

# shellcheck source=scripts/unix/lib/common.sh
. "$(dirname "${BASH_SOURCE[0]}")/lib/common.sh"

DEFAULT_DEBUG_PORT=5005

usage() {
    cat <<'EOF'
Usage: ./dev.sh run
       ./dev.sh debug [port]

  run           Run the application from the sources
  debug [port]  Run it with the debugger listening on localhost:port (default 5005): attach the IDE to it
EOF
}

valid_port() {
    case "$1" in
        "" | *[!0-9]*) return 1 ;;
    esac
    [ "${#1}" -le 5 ] && [ "$1" -ge 1 ] && [ "$1" -le 65535 ]
}

main() {
    local debug=false
    local port="$DEFAULT_DEBUG_PORT"
    if [ "$#" -gt 0 ]; then
        case "$1" in
            help | -h | --help)
                usage
                return 0
                ;;
            --debug)
                debug=true
                shift
                case "${1:-}" in
                    help | -h | --help)
                        usage
                        return 0
                        ;;
                esac
                if [ "$#" -gt 0 ]; then
                    valid_port "$1" || usage_error "Invalid port: $1"
                    port="$1"
                    shift
                fi
                ;;
        esac
    fi
    no_more_args "$@"
    require_commands mvn
    warn_if_infra_down
    if [ "$debug" = true ]; then
        log_info "The debugger listens on localhost:$port"
        maven spring-boot:run \
            "-Dspring-boot.run.jvmArguments=-agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=localhost:$port"
    else
        maven spring-boot:run
    fi
}

main "$@"
