# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

A public HTTP API for WCA puzzles: random scrambles, pictures of the scrambled puzzle, solutions, and scrambles for practising 3x3 algorithms, at `https://api.cubecrafter.app`. Kotlin, Spring Boot 4 (Spring MVC), JDK 21. Endpoints, error format and deployment setup are in `README.md`.

It replaces `scrambler-api`, an Azure Function, with a new design rather than a port. The Function's `GetScramble`/`GetRelay` routes, puzzle names like `THREE`, and base64 pictures in JSON were dropped on purpose. The API is meant to grow beyond scrambles: the Cube Crafter Discord bots are ordinary clients, so don't shape endpoints around them.

## Commands

On Windows PowerShell use `.\gradlew` in place of `./gradlew`.

```sh
./gradlew bootRun                                   # http://localhost:8080, Swagger UI at /docs
./gradlew build                                     # compile and test, as CI does
./gradlew test --tests "*PuzzleControllerTests"     # one class
./gradlew test --tests "*PuzzleControllerTests.puzzle IDs ignore case"   # one test, by its full name
docker build -t cube-crafter-api:dev .              # doesn't run the tests
./gradlew dependencies --write-locks                # after changing a dependency, see below
```

There is no linter.

## Architecture

One package per feature under `cubecrafter.app.cubecrafterapi`: `scramble/` and `trainer/`. `web/` holds settings shared by all.

In `scramble/`, `PuzzleController` owns everything about HTTP: limits, error statuses, caching and image links. `ScrambleService` wraps TNoodle (`org.worldcubeassociation.tnoodle`), which generates scrambles, draws them as SVG and solves some of them. `FourByFourSolver` calls the solver inside TNoodle's 4x4 scrambler directly. `PngRenderer` turns that SVG into a PNG with Batik.

In `trainer/`, `AlgorithmSet` holds the PLL, OLL and F2L cases with an algorithm each, and `TrainerService` builds scrambles that lead to them. `TrainerController` links to the pictures of `scramble/`.

- **Scrambles and pictures are separate requests.** A scramble response only links to its pictures, which are drawn when the link is opened. A picture depends on nothing but its URL, so it is served as `immutable`: clients keep an old picture for up to a year if the drawing changes.
- **Image links are built by the server** because megaminx scrambles contain `++` and line breaks, which must be percent-encoded. They are relative, so they work on both the public and the Docker network address.
- **`Puzzle` is a hand-written list of WCA events.** Its `id` is the WCA event ID used in URLs, not the enum name or TNoodle's. Several events share one of TNoodle's puzzles, and `PuzzleRegistry` has a variant we don't offer.
- **Trainer scrambles are found by the solver**, not taken from the algorithms, which would give the case away.
- **Errors** are `ResponseStatusException`s, which Spring turns into `application/problem+json`. The reason becomes the public `detail`.

## Things that are easy to break

- **Keep virtual threads off and the Tomcat thread count low.** TNoodle keeps a costly solver per thread, and scrambles are CPU work: a 3x3 one takes about 200 ms by design. That is also why `count` stops at 25. A trainer scramble takes 2 to 4 ms, so there it stops at 100.
- **A path outside `/v1/` isn't reachable in production** until it is added to the router rule in `deploy/lightsail/traefik/dynamic.yml`. CORS (`WebConfig`) and the OpenAPI description (`springdoc.paths-to-match`) cover only `/v1/**` too.
- **Never call TNoodle's `solveIn` on a puzzle without a `maxSolutionLength`.** On a Square-1 it can go on for longer than anybody waits, and on a 4x4 it fills the memory, which makes the JVM exit. `Puzzle.hasSolver` says what `ScrambleService.solve` can take.
- **TNoodle's 4x4 solver (`cs.threephase.Search`) skips moves it doesn't know, without an error.** It ignores `x`, `y` and `z` and reads `3Rw` as `Rw`, so `FourByFourSolver` translates those first. Its version in `build.gradle.kts` must be that of `lib-scrambles`.
- **The runtime image needs fonts**, because megaminx pictures contain text. Don't switch it to Alpine or distroless. The unit tests can't catch this; CI draws a megaminx inside the image.
- **Adding an endpoint or puzzle** changes the counts asserted in `PuzzleControllerTests` (8 paths, 18 puzzles) and the tables in `README.md`.
- **Tests prove the trainer's cases, but not their names.** If you change a case's name or number in `AlgorithmSet`, check it against the source named there.
- **Solutions to check are part of the URL.** Their length limit in `PuzzleController` and `server.max-http-request-header-size` have to change together. MockMvc doesn't know the latter, so `LongUrlTests` starts a real server.
- **`isSolved` of TNoodle's FTO is wrong for one that is turned as a whole.** Use `ScrambleService.isSolved`.
- **`org.timepedia.exporter.client.Exportable` looks unused, but no puzzle loads without it.** It stands in for gwtexporter, a TNoodle dependency that `build.gradle.kts` excludes because it declares no licence. If a TNoodle upgrade ends in a missing `org.timepedia` class, TNoodle has started to use another type of it.
- **`gradle.lockfile` pins every dependency, indirect ones too.** After changing one in `build.gradle.kts`, regenerate it with the command above and commit it, or the build fails with "not part of the dependency lock state". The Docker build has to copy it, or it runs without the locks.
- **Tests run concurrently** and share their application contexts (`src/test/resources/junit-platform.properties`), so they must not change shared state.

Spring Boot 4 moved some packages: `AutoConfigureMockMvc` is in `org.springframework.boot.webmvc.test.autoconfigure`, and Jackson 3 is `tools.jackson`.

## Deployment

A push to `master` runs CI, which sends the image to a Lightsail instance over SSH and runs `deploy/lightsail/deploy.sh` there. That script goes back to the previous container if the new one doesn't become healthy.

- The instance also runs the Go bot and its database. The container's memory and CPU limits protect them, and the API must not join the database's Docker network (`cubecrafter`); its own is `cubecrafter-api`.
- The container name `cube-crafter-api` is the address Traefik uses, and the one the Go bot is to use once it moves off the Azure Function (as of December 2026, both bots still call that).
- CI also copies `deploy/lightsail/traefik/` to the instance. Traefik reloads `dynamic.yml` (routes, limits) by itself; `up.sh` restarts it only when its own options change.
- Traefik's `inFlightReq` counts all clients together unless `sourceCriterion` is set, so keep it.
