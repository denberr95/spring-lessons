#!/usr/bin/env bash
# Removes the build output and the local logs.
set -euo pipefail

# shellcheck source=scripts/unix/lib/common.sh
. "$(dirname "${BASH_SOURCE[0]}")/lib/common.sh"

CLEANED_DIRECTORIES="bin logs target"

usage() {
    cat <<'EOF'
Usage: ./dev.sh clean

Remove the bin/, logs/ and target/ folders.
EOF
}

main() {
    local directory
    case "${1:-}" in
        help | -h | --help)
            usage
            return 0
            ;;
    esac
    no_more_args "$@"
    for directory in $CLEANED_DIRECTORIES; do
        if [ -d "$directory" ]; then
            run_command rm -rf "$directory"
        fi
    done
    log_info "Build output and logs removed"
}

main "$@"
