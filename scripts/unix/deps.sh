#!/usr/bin/env bash
# Writes the Maven dependency reports to logs/.
set -euo pipefail

# shellcheck source=scripts/unix/lib/common.sh
. "$(dirname "${BASH_SOURCE[0]}")/lib/common.sh"

usage() {
    cat <<'EOF'
Usage: ./dev.sh deps <report>

Reports:
  tree     Dependency tree, written to logs/maven-dependency-tree.log
  updates  Available dependency updates, written to logs/maven-dependency-updates.log
  plugins  Available plugin updates, written to logs/maven-plugin-updates.log
EOF
}

# Runs a Maven goal and writes its output to the report file.
write_report() {
    local goal="$1"
    local report="$2"
    mkdir -p logs
    printf '[INFO] $ mvn --file pom.xml --settings settings.xml --batch-mode %s > %s\n' "$goal" "$report"
    mvn --file pom.xml --settings settings.xml --batch-mode "$goal" >"$report"
    log_info "Report written to $report"
}

main() {
    local report="${1:-}"
    if [ "$#" -gt 0 ]; then
        shift
    fi
    case "$report" in
        help | -h | --help)
            usage
            return 0
            ;;
        tree | updates | plugins) ;;
        "") usage_error "Missing report" ;;
        *) usage_error "Unknown report: $report" ;;
    esac
    no_more_args "$@"
    require_commands mvn
    case "$report" in
        tree) write_report dependency:tree logs/maven-dependency-tree.log ;;
        updates) write_report versions:display-dependency-updates logs/maven-dependency-updates.log ;;
        plugins) write_report versions:display-plugin-updates logs/maven-plugin-updates.log ;;
    esac
}

main "$@"
