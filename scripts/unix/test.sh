#!/usr/bin/env bash
# Runs the tests with Maven. The integration tests need the local infrastructure.
set -euo pipefail

# shellcheck source=scripts/unix/lib/common.sh
. "$(dirname "${BASH_SOURCE[0]}")/lib/common.sh"

usage() {
    cat <<'EOF'
Usage: ./dev.sh test [maven arguments]

Run the tests. The arguments go to Maven, for example:
  ./dev.sh test -Dtest=BooksRestControllerTest
EOF
}

main() {
    case "${1:-}" in
        help | -h | --help)
            usage
            return 0
            ;;
    esac
    require_commands mvn
    warn_if_infra_down
    maven test "$@"
}

main "$@"
