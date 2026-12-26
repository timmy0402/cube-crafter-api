# Cube Crafter API

An HTTP API for WCA puzzles: random scrambles, and pictures of the scrambled puzzle. Built with Spring Boot and Kotlin on the WCA's own scramble library, [TNoodle](https://github.com/thewca/tnoodle-lib). It replaces [scrambler-api](https://github.com/timmy0402/scrambler-api), an Azure Function.

Base URL: `https://api.cubecrafter.app`. No key is needed. Interactive documentation is at `/docs`.

## Endpoints

| Endpoint | Returns |
|---|---|
| `GET /v1/puzzles` | The supported WCA events, as `[{"id": "333", "name": "3x3x3 Cube", "faces": ["B", "D", …]}, …]` |
| `GET /v1/puzzles/{id}/scrambles?count=1` | `count` (1–25) random scrambles, with links to their pictures |
| `GET /v1/puzzles/{id}/image.svg?scramble=…` | A picture of the scrambled puzzle |
| `GET /v1/puzzles/{id}/image.png?scramble=…&width=500` | The same as PNG. `width` (50–1000) is optional |
| `GET /v1/puzzles/{id}/solution?scramble=…` | A solution, as `{"puzzle": "333", "solution": "U R U' R'"}` |
| `GET /v1/puzzles/{id}/check?scramble=…&solution=…` | Whether the solution solves the scramble, as `{"puzzle": "333", "solved": true}` |

`{id}` is a WCA event ID: `222`, `333`, `444`, `555`, `666`, `777`, `minx`, `pyram`, `sq1`, `skewb`, `clock`, `333bf`, `333fm`, `333oh`, `444bf`, `555bf`, `333mbf` or `fto` (Face Turning Octahedron, an official event from January 2027). Scrambles are those of the event: blindfolded ones end in a random orientation, for example. For `333mbf` each scramble is one cube of the attempt, so `count` is the number of cubes.

```sh
curl "https://api.cubecrafter.app/v1/puzzles/333/scrambles"
```

```json
{
  "puzzle": "333",
  "scrambles": [
    {
      "scramble": "R U2 F'",
      "images": {
        "svg": "/v1/puzzles/333/image.svg?scramble=R%20U2%20F%27",
        "png": "/v1/puzzles/333/image.png?scramble=R%20U2%20F%27"
      }
    }
  ]
}
```

Use the links as given, relative to the base URL. If you build one yourself, percent-encode the whole scramble: a megaminx one contains `++` and line breaks. Pictures never change, so they may be cached.

Both pictures take `colors`, for a cube with other stickers: `&colors=U:ffffff,F:00ff00` gives each face named a colour as 6 hex digits. The `faces` in `/v1/puzzles` are the names to use. Faces left out keep their usual colour.

Solutions are short ones found by a computer: not a human method, and not always the shortest there is. They start from the puzzle as the scramble leaves it, so don't turn a blindfolded scramble back first. Only `222`, the 3x3x3 events, `pyram` and `skewb` have a solver; any other puzzle is a 400. `check` works for every puzzle, and doesn't mind how a solved cube is held.

Errors are [problem details](https://www.rfc-editor.org/rfc/rfc9457) (`application/problem+json`), and `detail` says what is wrong. An unknown puzzle is a 404 and any other wrong parameter a 400. Clients are limited to 60 requests a minute (bursts of 30) and 4 at once; beyond that the answer is a plain-text 429.

## Development

Needs JDK 21.

```sh
./gradlew bootRun   # http://localhost:8080
./gradlew test
```

Each feature has its own package under `cubecrafter.app.cubecrafterapi`. To offer another puzzle, add a line to `scramble/Puzzle.kt`.

## Deployment

A push to `master` that passes CI is deployed to the Lightsail instance (`.github/workflows/ci.yml`, `deploy/lightsail/deploy.sh`). If the new version doesn't become healthy, the old one is started again. The same job sets up Traefik and checks that the public address answers.

```
internet ── 443 ── traefik ──┐
                             ├── cube-crafter-api:8080     (Docker network "cubecrafter-api")
                     the bot ┘
```

Traefik handles HTTPS and the rate limits. The bot calls the API directly, so it isn't limited. The API isn't on the database's network.

One-time setup:

1. Check the instance has about 400 MB of memory free (`free -m`) and nothing on ports 80 and 443 (`sudo ss -ltnp`).
2. Open ports 80 and 443 in the Lightsail firewall, and point a DNS `A` record for `api.cubecrafter.app` to the instance's static IP.
3. In the GitHub repository, create an environment named `production` with the secrets `LIGHTSAIL_HOST`, `LIGHTSAIL_USER`, `LIGHTSAIL_SSH_KEY`, `LIGHTSAIL_HOST_KEY` and `ACME_EMAIL` (for the Let's Encrypt account).
