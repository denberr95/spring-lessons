#!/usr/bin/env bash
# Runs a clean build with every test and the JaCoCo coverage check.
set -euo pipefail

# shellcheck source=scripts/unix/lib/common.sh
. "$(dirname "${BASH_SOURCE[0]}")/lib/common.sh"

usage() {
    cat <<'EOF'
Usage: ./dev.sh verify [maven arguments]

Run a clean build with every test and the coverage check (95% of lines, 80% of branches).
The arguments go to Maven. The report is written to target/site/jacoco/index.html.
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
    maven clean verify "$@"
}

main "$@"
