#!/usr/bin/env bash
# Starts Traefik on the Lightsail instance, or replaces the running one. Run it
# once by hand, and again only to upgrade Traefik or change its options:
#
#   scp -r deploy/lightsail/traefik <instance>:
#   ssh <instance> bash traefik/up.sh <email for Let's Encrypt>
#
# dynamic.yml, beside this script, holds the routes and limits. Traefik watches
# it, so keep the folder on the instance. Before the first run, api.cubecrafter.app
# must point to the instance, with ports 80 and 443 open: Let's Encrypt checks both.
set -euo pipefail

readonly IMAGE=traefik:v3.8.3
readonly CONTAINER=traefik
readonly NETWORK=cubecrafter-api
readonly CERTS=traefik-certs # a volume, so certificates outlive the container

email=${1:?usage: up.sh <email for Let\'s Encrypt>}
dir=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)

docker network inspect "$NETWORK" >/dev/null 2>&1 || docker network create "$NETWORK" >/dev/null
docker pull -q "$IMAGE"
docker rm -f "$CONTAINER" >/dev/null 2>&1 || true
docker run -d --name "$CONTAINER" \
	--network "$NETWORK" \
	--restart unless-stopped \
	--memory 128m \
	--log-driver json-file --log-opt max-size=10m --log-opt max-file=3 \
	-p 80:80 -p 443:443 \
	-v "$dir:/etc/traefik/dynamic:ro" \
	-v "$CERTS:/certs" \
	"$IMAGE" \
	--providers.file.filename=/etc/traefik/dynamic/dynamic.yml \
	--entrypoints.web.address=:80 \
	--entrypoints.web.http.redirections.entrypoint.to=websecure \
	--entrypoints.web.http.redirections.entrypoint.scheme=https \
	--entrypoints.websecure.address=:443 \
	--certificatesresolvers.letsencrypt.acme.tlschallenge=true \
	--certificatesresolvers.letsencrypt.acme.email="$email" \
	--certificatesresolvers.letsencrypt.acme.storage=/certs/acme.json \
	--certificatesresolvers.letsencrypt.acme.caserver="${ACME_CA:-https://acme-v02.api.letsencrypt.org/directory}" \
	>/dev/null
docker ps --filter "name=^${CONTAINER}\$" --format '{{.Names}} {{.Image}} {{.Status}}'
