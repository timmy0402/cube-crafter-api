#!/usr/bin/env bash
# Deploys one image of the API on the Lightsail instance. CI runs it over SSH,
# after `docker load` has put cube-crafter-api:<tag> on the instance:
#
#   ssh <instance> bash -s -- <tag> < deploy/lightsail/deploy.sh
#
# It replaces the running container, waits until the new one is healthy, and
# goes back to the old one if it isn't. The API is away for the few seconds the
# new one takes to start; Traefik answers 502 meanwhile.
set -euo pipefail

readonly IMAGE=cube-crafter-api
# Traefik and the bot reach the API by this name, so it is part of its address.
readonly CONTAINER=cube-crafter-api
readonly PREVIOUS=$CONTAINER-previous
# Shared with Traefik and the bot only. The database is on another network,
# which this public service must not join.
readonly NETWORK=cubecrafter-api
readonly HEALTHY_TIMEOUT=90
readonly KEEP_IMAGES=5

tag=${1:?usage: deploy.sh <image tag>}
image="$IMAGE:$tag"

exists() { docker container inspect "$1" >/dev/null 2>&1; }

if ! docker image inspect "$image" >/dev/null 2>&1; then
	echo "image $image isn't on this instance: docker load it first" >&2
	exit 1
fi
docker network inspect "$NETWORK" >/dev/null 2>&1 || docker network create "$NETWORK" >/dev/null

# 1. Set the running container aside. One already set aside is left over from
# a deploy that was cut short: it is the one to go back to if nothing else runs.
if exists "$CONTAINER"; then
	if exists "$PREVIOUS"; then docker rm -f "$PREVIOUS" >/dev/null; fi
	echo "== stopping the running API"
	docker stop -t 30 "$CONTAINER" >/dev/null
	docker rename "$CONTAINER" "$PREVIOUS"
fi

# 2. Start the new image. The memory and CPU limits protect the bot, which
# runs on the same machine.
echo "== starting $image"
docker run -d --name "$CONTAINER" \
	--network "$NETWORK" \
	--restart unless-stopped \
	--stop-timeout 30 \
	--memory 512m --cpus 1 \
	--log-driver json-file --log-opt max-size=20m --log-opt max-file=3 \
	"$image" >/dev/null

# 3. Wait for the image's health check. A restart means the API exited, so
# there is no point waiting longer.
deadline=$((SECONDS + HEALTHY_TIMEOUT))
while true; do
	read -r health restarts < <(docker container inspect --format '{{.State.Health.Status}} {{.RestartCount}}' "$CONTAINER")
	if [[ "$health" == healthy ]]; then
		break
	fi
	if [[ "$health" == unhealthy ]] || ((restarts > 0)) || ((SECONDS >= deadline)); then
		echo "$image didn't become healthy ($health, restarts: $restarts); its logs:" >&2
		docker logs --tail 100 "$CONTAINER" >&2 2>&1
		docker rm -f "$CONTAINER" >/dev/null
		if exists "$PREVIOUS"; then
			docker rename "$PREVIOUS" "$CONTAINER"
			docker start "$CONTAINER" >/dev/null
			echo "went back to $(docker container inspect --format '{{.Config.Image}}' "$CONTAINER")" >&2
		fi
		exit 1
	fi
	sleep 1
done
if exists "$PREVIOUS"; then docker rm "$PREVIOUS" >/dev/null; fi
echo "== $image is running"
docker ps --filter "name=^${CONTAINER}\$" --format '{{.Names}} {{.Image}} {{.Status}}'

# 4. Keep the newest KEEP_IMAGES images. An image a container still uses can't
# be removed, so failures are ignored.
docker image ls "$IMAGE" --format '{{.CreatedAt}}	{{.Repository}}:{{.Tag}}' |
	sort -r | cut -f2 | tail -n +"$((KEEP_IMAGES + 1))" |
	while read -r old; do
		if [[ "$old" != "$image" ]]; then
			docker image rm "$old" >/dev/null 2>&1 || true
		fi
	done
