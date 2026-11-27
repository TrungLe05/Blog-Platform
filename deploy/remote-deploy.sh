#!/usr/bin/env bash
# Runs on the EC2 host (called by deploy.sh). Pulls the requested images and restarts the stack with
# docker compose; if the new release does not become healthy, the previous one is started again.
#
# Files in this directory (/opt/codequill):
#   .env                     app settings and secrets, created once by hand (see production.env.example)
#   docker-compose.prod.yml  copied here on every deploy
#   release.env              images of the running release (written by this script)
#   release.env.previous     the release before it, used for rollback
#
# By hand, e.g. to roll back:  cp release.env.previous release.env && bash remote-deploy.sh --restart
set -euo pipefail
cd "$(dirname "$0")"

compose() {
  docker compose -p codequill -f docker-compose.prod.yml --env-file .env --env-file release.env "$@"
}

if [ ! -f .env ]; then
  echo "ERROR: $(pwd)/.env is missing. Create it from .env.production.example first." >&2
  exit 1
fi

if [ "${1:-}" = "--restart" ]; then
  compose up -d --remove-orphans --wait --wait-timeout 300
  exit 0
fi

: "${IMAGE_TAG:?IMAGE_TAG is required}"
: "${BACKEND_IMAGE:?BACKEND_IMAGE is required}"
: "${FRONTEND_IMAGE:?FRONTEND_IMAGE is required}"

# Registry token from stdin (empty when the images are public)
token=""
if [ ! -t 0 ]; then token="$(cat)"; fi
if [ -n "$token" ] && [ -n "${REGISTRY_USER:-}" ]; then
  printf '%s' "$token" | docker login ghcr.io -u "$REGISTRY_USER" --password-stdin >/dev/null
  trap 'docker logout ghcr.io >/dev/null 2>&1 || true' EXIT
fi

[ -f release.env ] && cp release.env release.env.previous
cat > release.env <<EOF
BACKEND_IMAGE=$BACKEND_IMAGE
FRONTEND_IMAGE=$FRONTEND_IMAGE
IMAGE_TAG=$IMAGE_TAG
EOF

echo "==> Pulling $IMAGE_TAG"
compose pull

echo "==> Starting $IMAGE_TAG"
if compose up -d --remove-orphans --wait --wait-timeout 300; then
  echo "==> $IMAGE_TAG is running and healthy"
  compose ps
  # dangling layers only; images of the previous release stay for a rollback
  docker image prune -f >/dev/null
  exit 0
fi

echo "!!! $IMAGE_TAG did not become healthy. Backend log:" >&2
compose logs --tail 80 backend >&2 || true
if [ -f release.env.previous ]; then
  echo "==> Rolling back to the previous release" >&2
  cp release.env.previous release.env
  compose up -d --remove-orphans --wait --wait-timeout 300 || true
fi
exit 1
