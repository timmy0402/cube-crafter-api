# Cube Crafter API

An HTTP API for WCA puzzles: random scrambles, pictures of the scrambled puzzle, solutions, and scrambles to practise 3x3 algorithms with. Built with Spring Boot and Kotlin on the WCA's own scramble library, [TNoodle](https://github.com/thewca/tnoodle-lib). It replaces [scrambler-api](https://github.com/timmy0402/scrambler-api), an Azure Function.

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
| `GET /v1/trainer/{set}` | The cases of an algorithm set (`pll`, `oll` or `f2l`), as `[{"id": "T", "name": "T perm"}, …]` |
| `GET /v1/trainer/{set}/scrambles?case=T&count=1` | `count` (1–100) random 3x3 scrambles that lead to the case. Without `case`, each leads to a random one |

`{id}` is a WCA event ID: `222`, `333`, `444`, `555`, `666`, `777`, `minx`, `pyram`, `sq1`, `skewb`, `clock`, `333bf`, `333fm`, `333oh`, `444bf`, `555bf`, `333mbf` or `fto` (Face Turning Octahedron, an official event from January 2027). Scrambles are those of the event: blindfolded ones end in a random orientation, for example. For `333mbf` each scramble is one cube of the attempt, so `count` is the number of cubes.

The API keeps 25 scrambles of each puzzle ready, for all clients together, and replaces those it gives out. So the first 25 usually come at once, and any more have to be made first, which can take several seconds. `333` and `333oh` share their 25, and so do `333bf` and `333mbf`.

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

Both pictures take `colors`, for a puzzle with other stickers: `&colors=U:ffffff,F:00ff00` gives each face named a colour as 6 hex digits. The `faces` in `/v1/puzzles` are the names to use. Faces left out keep their usual colour.

Solutions are short ones found by a computer: not a human method, and not always the shortest there is. They start from the puzzle as the scramble leaves it, so don't turn a blindfolded scramble back first. Only `222`, the 3x3x3 events, `pyram` and `skewb` have a solver; any other puzzle is a 400.

`check` works for every puzzle, and doesn't mind how a solved one is held. The solution may have up to 5000 characters. Cubes take WCA notation, and also `x`, `y` and `z`, `R2'` for `R2`, and on a 3x3x3 `M`, `E`, `S` and lowercase wide turns such as `r`. On bigger cubes write `Rw` or `3Rw`: `M` and `r` aren't taken there, because they don't mean the same to everybody. If a move is refused, `detail` says which.

Trainer scrambles leave the case on the U face, with the solved part at the bottom. An F2L pair belongs in the front right slot. Turns of the last layer, the PLL under an OLL case and the last layer above an F2L case are random. OLL and F2L cases are numbered as on [SpeedCubeDB](https://speedcubedb.com/a/3x3); some lists count a solved F2L pair as number 37, which makes our 37 to 41 their 38 to 42.

```json
{
  "set": "pll",
  "scrambles": [
    {
      "case": {"id": "T", "name": "T perm"},
      "scramble": "R F' R2 F' R2 D2 B' L2 B D2 F' R2 U2 F2 R F2 U2 F2 U2",
      "images": {
        "svg": "/v1/puzzles/333/image.svg?scramble=R%20F%27%20R2%20F%27%20R2%20D2%20B%27%20L2%20B%20D2%20F%27%20R2%20U2%20F2%20R%20F2%20U2%20F2%20U2",
        "png": "/v1/puzzles/333/image.png?scramble=R%20F%27%20R2%20F%27%20R2%20D2%20B%27%20L2%20B%20D2%20F%27%20R2%20U2%20F2%20R%20F2%20U2%20F2%20U2"
      }
    }
  ]
}
```

Errors are [problem details](https://www.rfc-editor.org/rfc/rfc9457) (`application/problem+json`), and `detail` says what is wrong. An unknown puzzle or algorithm set is a 404 and any other wrong parameter a 400. Clients are limited to 60 requests a minute (bursts of 30) and 4 at once; beyond that the answer is a plain-text 429.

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

After each deploy the API uses its CPU for about 40 seconds to get the scrambles ready. It answers requests meanwhile, but more slowly.

One-time setup:

1. Check the instance has at least 512 MB of memory free (`free -m`), which is the API's limit, and nothing on ports 80 and 443 (`sudo ss -ltnp`).
2. Open ports 80 and 443 in the Lightsail firewall, and point a DNS `A` record for `api.cubecrafter.app` to the instance's static IP.
3. In the GitHub repository, create an environment named `production` with the secrets `LIGHTSAIL_HOST`, `LIGHTSAIL_USER`, `LIGHTSAIL_SSH_KEY`, `LIGHTSAIL_HOST_KEY` and `ACME_EMAIL` (for the Let's Encrypt account).
