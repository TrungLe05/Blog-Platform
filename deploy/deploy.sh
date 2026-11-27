#!/usr/bin/env bash
# Runs on the CI runner (cd.yml): copies the compose file and the server script to the EC2 host,
# then runs remote-deploy.sh there. Can also be run by hand from a machine that has the key:
#
#   EC2_HOST=1.2.3.4 EC2_USER=ubuntu EC2_SSH_KEY="$(cat ~/.ssh/codequill-deploy)" \
#   IMAGE_TAG=abc123def456 BACKEND_IMAGE=ghcr.io/owner/codequill-backend \
#   FRONTEND_IMAGE=ghcr.io/owner/codequill-frontend \
#   REGISTRY_USER=<github user> REGISTRY_TOKEN=<token with read:packages> bash deploy/deploy.sh
set -euo pipefail

: "${EC2_HOST:?EC2_HOST is required}"
: "${EC2_USER:?EC2_USER is required}"
: "${EC2_SSH_KEY:?EC2_SSH_KEY is required}"
: "${IMAGE_TAG:?IMAGE_TAG is required}"
: "${BACKEND_IMAGE:?BACKEND_IMAGE is required}"
: "${FRONTEND_IMAGE:?FRONTEND_IMAGE is required}"
EC2_PORT="${EC2_PORT:-22}"
APP_DIR="${APP_DIR:-/opt/codequill}"
SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"

workdir="$(mktemp -d)"
trap 'rm -rf "$workdir"' EXIT
key="$workdir/key"
known_hosts="$workdir/known_hosts"

printf '%s\n' "$EC2_SSH_KEY" > "$key"
chmod 600 "$key"

if [ -n "${EC2_KNOWN_HOSTS:-}" ]; then
  printf '%s\n' "$EC2_KNOWN_HOSTS" > "$known_hosts"
else
  # Trust on first use; set the EC2_KNOWN_HOSTS secret to pin the host key instead.
  echo "::warning::EC2_KNOWN_HOSTS is not set; trusting the host key ssh-keyscan returns."
  ssh-keyscan -T 15 -p "$EC2_PORT" "$EC2_HOST" > "$known_hosts" 2>/dev/null
fi

ssh_opts=(-i "$key" -p "$EC2_PORT" -o UserKnownHostsFile="$known_hosts" -o StrictHostKeyChecking=yes
          -o ConnectTimeout=20 -o ServerAliveInterval=15 -o BatchMode=yes)
target="$EC2_USER@$EC2_HOST"

echo "==> Uploading compose file and scripts to $target:$APP_DIR"
ssh "${ssh_opts[@]}" "$target" "mkdir -p '$APP_DIR'"
scp -P "$EC2_PORT" -i "$key" -o UserKnownHostsFile="$known_hosts" -o StrictHostKeyChecking=yes -o BatchMode=yes \
  "$SCRIPT_DIR/docker-compose.prod.yml" "$SCRIPT_DIR/remote-deploy.sh" "$target:$APP_DIR/"

echo "==> Deploying $IMAGE_TAG"
# The registry token goes through stdin so it never shows up in a process list on the server.
remote_env=$(printf 'IMAGE_TAG=%q BACKEND_IMAGE=%q FRONTEND_IMAGE=%q REGISTRY_USER=%q' \
  "$IMAGE_TAG" "$BACKEND_IMAGE" "$FRONTEND_IMAGE" "${REGISTRY_USER:-}")
printf '%s' "${REGISTRY_TOKEN:-}" | ssh "${ssh_opts[@]}" "$target" "$remote_env bash '$APP_DIR/remote-deploy.sh'"
