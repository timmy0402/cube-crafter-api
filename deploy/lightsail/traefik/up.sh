#!/usr/bin/env bash
# Makes sure Traefik runs on the Lightsail instance with the options below. CI
# runs it on every deploy, after copying this folder to the instance:
#
#   scp -r deploy/lightsail/traefik <instance>:
#   ssh <instance> bash traefik/up.sh <email for Let's Encrypt>
#
# A container that already runs with these options is left alone, so a deploy
# doesn't cut connections. Changes to dynamic.yml, which holds the routes and
# limits, need no restart: Traefik watches the file in this folder.
#
# api.cubecrafter.app must point to the instance, with port 443 open, or Let's
# Encrypt refuses the certificate. Port 80 only redirects to 443.
set -euo pipefail

readonly IMAGE=traefik:v3.8.3
readonly CONTAINER=traefik
readonly NETWORK=cubecrafter-api
readonly CERTS=traefik-certs # a volume, so certificates outlive the container

email=${1:?usage: up.sh <email for Let\'s Encrypt>}
dir=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)

run=(
	--name "$CONTAINER"
	--network "$NETWORK"
	--restart unless-stopped
	--memory 128m
	--log-driver json-file --log-opt max-size=10m --log-opt max-file=3
	-p 80:80 -p 443:443
	-v "$dir:/etc/traefik/dynamic:ro"
	-v "$CERTS:/certs"
	"$IMAGE"
	--providers.file.filename=/etc/traefik/dynamic/dynamic.yml
	--entrypoints.web.address=:80
	--entrypoints.web.http.redirections.entrypoint.to=websecure
	--entrypoints.web.http.redirections.entrypoint.scheme=https
	--entrypoints.websecure.address=:443
	--certificatesresolvers.letsencrypt.acme.tlschallenge=true
	--certificatesresolvers.letsencrypt.acme.email="$email"
	--certificatesresolvers.letsencrypt.acme.storage=/certs/acme.json
	--certificatesresolvers.letsencrypt.acme.caserver="${ACME_CA:-https://acme-v02.api.letsencrypt.org/directory}"
)

# The container carries a hash of its options, to tell whether they changed.
options=$(printf '%s\n' "${run[@]}" | sha256sum | cut -c1-16)
current=$(docker container inspect --format '{{.State.Running}} {{index .Config.Labels "options"}}' "$CONTAINER" 2>/dev/null || true)

if [[ "$current" == "true $options" ]]; then
	echo "== traefik already runs with these options"
else
	echo "== starting traefik"
	docker network inspect "$NETWORK" >/dev/null 2>&1 || docker network create "$NETWORK" >/dev/null
	docker pull -q "$IMAGE" >/dev/null
	docker rm -f "$CONTAINER" >/dev/null 2>&1 || true
	docker run -d --label "options=$options" "${run[@]}" >/dev/null
fi
docker ps --filter "name=^${CONTAINER}\$" --format '{{.Names}} {{.Image}} {{.Status}}'
