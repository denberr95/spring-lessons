#!/usr/bin/env bash
# Formats the Java sources with Spotless (Google Java Style).
set -euo pipefail

# shellcheck source=scripts/unix/lib/common.sh
. "$(dirname "${BASH_SOURCE[0]}")/lib/common.sh"

usage() {
    cat <<'EOF'
Usage: ./dev.sh format

Apply the Google Java Style to the Java sources with Spotless.
EOF
}

main() {
    case "${1:-}" in
        help | -h | --help)
            usage
            return 0
            ;;
    esac
    no_more_args "$@"
    require_commands mvn
    maven spotless:apply
}

main "$@"
