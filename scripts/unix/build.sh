#!/usr/bin/env bash
# Packages the application JAR into bin/.
set -euo pipefail

# shellcheck source=scripts/unix/lib/common.sh
. "$(dirname "${BASH_SOURCE[0]}")/lib/common.sh"

usage() {
    cat <<'EOF'
Usage: ./dev.sh build [--skip-tests]

Run a clean build and write the JAR to bin/app.jar.
  --skip-tests  Skip the tests: the build does not need the local infrastructure
EOF
}

main() {
    local skip_tests=false
    if [ "$#" -gt 0 ]; then
        case "$1" in
            help | -h | --help)
                usage
                return 0
                ;;
            --skip-tests)
                skip_tests=true
                shift
                ;;
        esac
    fi
    no_more_args "$@"
    require_commands mvn
    if [ "$skip_tests" = true ]; then
        maven clean package -DskipTests=true
    else
        warn_if_infra_down
        maven clean package
    fi
}

main "$@"
