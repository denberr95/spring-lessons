#!/usr/bin/env bash
# Installs, runs or updates the pre-commit hooks.
set -euo pipefail

# shellcheck source=scripts/unix/lib/common.sh
. "$(dirname "${BASH_SOURCE[0]}")/lib/common.sh"

usage() {
    cat <<'EOF'
Usage: ./dev.sh hooks <action>

Actions:
  install  Install the pre-commit and commit-msg Git hooks
  run      Run every hook on every file
  update   Update the hook revisions in .pre-commit-config.yaml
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
            return 0
            ;;
        install | run | update) ;;
        "") usage_error "Missing action" ;;
        *) usage_error "Unknown action: $action" ;;
    esac
    no_more_args "$@"
    require_commands pre-commit
    case "$action" in
        install) run_command pre-commit install ;;
        run) run_command pre-commit run --all-files ;;
        update) run_command pre-commit autoupdate ;;
    esac
}

main "$@"
