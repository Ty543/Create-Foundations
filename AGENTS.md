# Agent guide for Create: Foundry

Shared conventions for OpenAI Codex and JT's Grok Bot Minecraft Mod Team. Deep dives: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md), [docs/TESTING.md](docs/TESTING.md), [CONTRIBUTING.md](CONTRIBUTING.md).

## Project and stack

Create: Foundry (`create_foundry`), version `0.1.0-dev` (Gradle `1.21.1-0.1.0-dev`). Values below are from `build.gradle` and `src/main/resources/META-INF/neoforge.mods.toml`.

| Layer | Version |
|---|---|
| Minecraft | 1.21.1 |
| NeoForge | 21.1.268 |
| Java | 21 |
| Create | 6.0.10-280 (`create-1.21.1:6.0.10-280:slim`) |
| Package | `dev.foundry` |

- `src/` — Java under `src/main/java/dev/foundry`; assets, localization, and datapack JSON under `src/main/resources`
- `design/` — `forms.tsv`, `lessons.tsv`, and `models/*.geo.json` generator sources
- `docs/` — architecture, testing, and `requirements.csv`
- `tools/` — generators (`assets.py`, `bills.py`, `matrix.py`, `schematic.py`), `audit.py`, and `distribute.py`

## Branch and coordination

- One short-lived branch per feature or fix, from the latest `origin/main`. Leave other contributors' branches intact.
- OpenAI Codex: `codex/<feature>`. Grok Bot team: `grok/<feature>`.
- Coordinate on an issue before editing shared files: `design/forms.tsv`, packet codes in `src/main/java/dev/foundry/Control.java`, controller menu codes, or persistent data formats.
- Reference IDs from `docs/requirements.csv` and list the files you expect to change.

## Ownership map

- **Mod Architect** — architecture, registries, networking/packet contracts, persistent data formats, and feature specs.
- **Gameplay Engineer** — Java gameplay code, client/server separation, and server-side validation.
- **Assets & Data Designer** — `design/` tables (`forms.tsv`, `lessons.tsv`), `tools/` asset generators, models, textures, localization, and datapack JSON.
- **QA & Build Engineer** — Gradle builds, `tools/audit.py`, `runPackagedTests` (base and `-PwithTools -PwithFlight`), GameTests, crash debugging, and release packaging.
- **OpenAI Codex** — works on `codex/*` branches under the same invariants, shared-file coordination, and verification checks.

## Verification

Run the Gradle wrapper with Java 21. Commands from `CONTRIBUTING.md`:

```sh
./gradlew build
python3 tools/audit.py build/libs/create_foundry-1.21.1-0.1.0-dev.jar
./gradlew runPackagedTests
./gradlew runPackagedTests -PwithTools -PwithFlight
```

Confirm GameTest discovered and ran the expected tests. Use a disposable world. See `docs/TESTING.md` for GameTest names and profile notes.

## Key invariants

- Preserve `design/forms.tsv` row order. Indices are part of saves and research masks.
- Keep client rendering separate from server actions. Validate owner, target, distance, available inputs, capacity, and cooldown on the server.
- Edit generator sources in `tools/` or `design/`. Regenerate and inspect the diff.
- Keep saves, dependency caches, other mods, account files, tokens, and private logs out of Git.
