# DominionClient

Optional client-side 3D territory borders for the [Dominion](https://github.com/LunaDeerMC/Dominion) Minecraft
territory plugin.

DominionClient consists of two independent Gradle projects in one repository:

```text
DominionClient/
├── client/     Fabric client mod (Minecraft 26.3, Java 25)
└── adapter/    Paper/Bukkit plugin using DominionAPI (Java 25)
```

The server plugin is optional for **players**. A player without the Fabric mod keeps Dominion's normal behavior;
the adapter only talks to clients that completed a handshake.

## Requirements

| Component | Version |
|---|---|
| Minecraft | 26.3 |
| Java | 25 |
| Fabric Loader | 0.20.1 |
| Fabric API | 0.168.0+26.3 |
| Paper API | 26.3 (also Folia 26.3) |
| DominionAPI | 4.9.7 (compile only) |
| Dominion | 4.9.x |

## Build

Each project has its own Gradle wrapper and settings file; they are **not** a multi-project build.

```bash
cd client
./gradlew build
# -> client/build/libs/dominionclient-1.0.0.jar

cd ../adapter
./gradlew build
# -> adapter/build/libs/DominionClient-adapter-1.0.0.jar
```

`DominionAPI` is declared `compileOnly`, so it is not bundled in the adapter jar.

## CI and releases

GitHub Actions workflows live in `.github/workflows/`:

- **CI** (`ci.yml`) runs on pull requests and pushes to `main`. It builds `client` and `adapter` in parallel on
  Java 25, verifies the expected jars, and checks that DominionAPI is not bundled in the adapter.
- **Release** (`release.yml`) runs when a `v*` tag is pushed. It verifies that the tag version matches
  `client/gradle.properties` and `adapter/gradle.properties`, rebuilds both projects, and publishes a GitHub
  Release with both jars and a `SHA256SUMS.txt` file.

Tag format: `v<version>`, for example `v1.0.0`. Before tagging, update the `version` in **both**
`client/gradle.properties` and `adapter/gradle.properties` to the same value.

## Installation

1. Install Dominion on the Paper server.
2. Put `DominionClient-adapter-1.0.0.jar` in the server's `plugins/` directory and restart.
3. On each client that wants custom borders, install Fabric Loader, Fabric API, and
   `dominionclient-1.0.0.jar` into `mods/`.
4. Players without the mod do not need to change anything.

The adapter's `config.yml` controls crossing/`/dom info` behavior, duration, fades, the fallback color and debug
logging. The client's `config/dominionclient.json` controls border line width, chunk guides, crossing-grid
visibility/line width, color override and render distance.

## How it works

```text
Dominion (Paper)
    │ DominionAPI events / cache
    ▼
DominionClient Adapter (Paper plugin)
    │ Minecraft Plugin Message: dominionclient:main
    ▼
DominionClient (Fabric client mod)
    │
    ▼
LevelRenderEvents.BEFORE_GIZMOS -> Gizmos -> thick border edges + chunk guides
```

- The client sends `HELLO` when it joins.
- The adapter validates the protocol version, stores a per-player session and replies with `WELCOME`.
- Only handshaken players receive `SHOW_BORDER`, `HIDE_BORDER`, `SYNC_BORDER` or `CROSSING_GRID`.
- The client parses messages off the network path into immutable `BorderData` and updates `BorderManager` on the
  client thread. Rendering only reads a per-frame snapshot.
- Entering, leaving and switching dominions are driven by `PlayerCrossDominionBorderEvent`; movement inside a
  dominion does not fire that event, so no duplicate data is sent.
- `/dom info` is observed with `PlayerCommandPreprocessEvent`, then the target is resolved one tick later with
  `DominionAPI#getDominion(Location)` (which is exactly what Dominion's `/dom info` shows).
- On Folia, the delayed command task is scheduled on the player's `EntityScheduler`; replies and border messages are
  sent from the player's region thread (or handed off to it), and `plugin.yml` declares `folia-supported: true`.

### Client rendering API

The client uses the same gizmo primitives as Minecraft's F3+G chunk border renderer:

- `net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.BEFORE_GIZMOS`
- `net.minecraft.gizmos.Gizmos#line(Vec3, Vec3, int, float)`
- `net.minecraft.world.phys.Vec3`

`BEFORE_GIZMOS` fires inside vanilla's level submission step, immediately before the gizmo collection is
finalised. Adding `Gizmos.line(...)` there puts the border into the normal vanilla frame graph, so it gets the
same thick, depth-tested line rendering as F3+G. The border uses 4 px lines by default, plus optional vertical
guides every 16 blocks along the walls. The crossing effect uses a separate 3x3 grid drawn on the crossed face
for about one second. No custom framebuffer, render pass, GL state or Mixin is involved.

## Protocol v2

Channel: `dominionclient:main`. All values are big endian. Every message starts with:

| Field | Type | Notes |
|---|---|---|
| magic | 2 bytes | `D`, `C` |
| version | unsigned short | currently `2` |
| type | byte | see below |

| Type | Direction | Purpose |
|---|---|---|
| `HELLO` (1) | client → server | client version + capability bits |
| `WELCOME` (2) | server → client | status + server version + capability bits |
| `SHOW_BORDER` (3) | server → client | draw/replace one border |
| `HIDE_BORDER` (4) | server → client | hide one border, or all when id is 0 |
| `SYNC_BORDER` (5) | server → client | replace the complete client border state |
| `CROSSING_GRID` (6) | server → client | transient 3x3 grid on the face just crossed |

`SHOW_BORDER` body:

```text
long   border id (positive, session-local)
string dimension (namespaced key, max 128 bytes)
int    minX, minY, minZ
int    maxX, maxY, maxZ
int    RGB color (24 bit)
int    duration millis (0 = until hidden)
int    fade-in millis
int    fade-out millis
byte   style (0 = 3D wireframe)
byte   reserved flags (must be 0)
```

`HIDE_BORDER`: `long border id` (0 hides all). `SYNC_BORDER`: `short count` (max 8) followed by that many border
bodies. Strings are an unsigned short byte length followed by UTF-8.

`CROSSING_GRID` body:

```text
string dimension
byte   face (0=WEST, 1=EAST, 2=NORTH, 3=SOUTH, 4=DOWN, 5=UP)
int    face plane coordinate
int    centerX, centerY, centerZ
byte   cells (3 for the requested 3x3 grid, max 9)
int    RGB color
int    duration millis
int    fade-out millis
byte   reserved flags (must be 0)
```

Validation on both sides: 4096-byte message cap, bounded string lengths, coordinate range checks, normalized
bounds, duration/fade limits, no trailing bytes, and strict protocol-version checks.

## DominionAPI used

- `cn.lunadeer.dominion.api.DominionAPI#getInstance()`
- `DominionAPI#getDominion(org.bukkit.Location)`
- `DominionDTO#getWorld()`, `#getCuboid()`, `#getColorR/G/B()`, `#getEnvFlagValue(Flags.SHOW_BORDER)`
- `cn.lunadeer.dominion.events.PlayerCrossDominionBorderEvent` (`getPlayer()`, `getFrom()`, `getTo()`)
- `cn.lunadeer.dominion.events.PlayerMoveOutDominionEvent` (null dominion = deleted while inside)
- `cn.lunadeer.dominion.api.dtos.flag.Flags.SHOW_BORDER`

No Dominion internal classes, reflection, NMS or packet libraries are used.

## Testing

1. Start Paper with Dominion and the adapter; start a Fabric client with the mod.
2. Join and walk into a dominion: a 3D wireframe should appear and fade in.
3. Walk out: it should fade out. Walk directly into another dominion: it should switch.
4. Run `/dom info` inside a dominion: the same border should refresh.
5. Join with a vanilla client: Dominion's own output and border behavior must be unchanged.
6. Change dimension / disconnect: no stale border should remain.

## Known limitations

- **Per-player replacement of Dominion's original effect:** Dominion 4.9.x has no public API, event, flag or hook
  that lets another plugin suppress border rendering for one player. Its border is drawn by internal
  `BorderRenderUtil` calls (particles on crossing, BlockDisplays for area editing) and is already sent per player.
  The adapter therefore does **not** globally disable Dominion's border. When `show_border` is enabled, a mod
  player can see both the custom wireframe and Dominion's short crossing particle effect. Fixing that requires an
  upstream cancellable border event or a per-player toggle in Dominion; packet/particle filtering would be an
  unverified hack and is intentionally not implemented.
- `/dom info` in Dominion 4.9.x has no target argument; it describes the dominion at the sender's location. The
  adapter follows that behavior. The old GUI "size info" screen is not a command and is not intercepted.
- Folia is supported through `EntityScheduler`; `/dom info` uses `runDelayed` on the player, and channel writes are
  handed to the player's region thread when needed. Test on the target Folia build before production rollout.
- Config changes require a restart; there is no reload command in this first phase.
- Only border and crossing-grid display are implemented; no minimap, chat, map color or other Dominion features.
- The crossing grid is currently generated only for vertical walls. Flying in through the top/bottom shows the
  border but no grid, because a player standing on the floor is always at distance zero from the bottom face.
