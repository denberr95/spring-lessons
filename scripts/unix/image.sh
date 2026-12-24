#!/usr/bin/env bash
# Builds the container image of the application.
set -euo pipefail

# shellcheck source=scripts/unix/lib/common.sh
. "$(dirname "${BASH_SOURCE[0]}")/lib/common.sh"

IMAGE_TAG="spring-lessons:latest"

usage() {
    cat <<'EOF'
Usage: ./dev.sh image

Package the JAR without the tests, then build the spring-lessons:latest image from the Containerfile.
The JRE image tag comes from IMAGE_JRE in collections/.env.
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
    require_commands mvn podman
    require_env_file
    local image_jre
    image_jre="$(env_value IMAGE_JRE)"
    maven clean package -DskipTests=true
    run_command podman build --rm=true --file Containerfile --build-arg "IMAGE_JRE=$image_jre" --tag "$IMAGE_TAG" .
}

main "$@"
