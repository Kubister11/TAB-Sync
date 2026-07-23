# TAB-Sync

Addon for [TAB](https://github.com/NEZNAMY/TAB) that **synchronizes tablist players across sector servers**.

Each sector (a separate Paper backend) runs this plugin. Every server
publishes its online players over the [`dev.kubister11:messenger`](https://central.sonatype.com/artifact/dev.kubister11/messenger)
library (**NATS** transport); every server subscribes to the others and injects
their players into the local tablist with **PacketEvents** (shaded in — no
external plugin needed). Result: players see everyone from every sector in one
tab list — with skins, ping and TAB-formatted names.

Nothing runs on the proxy.

## Requirements

- **Java 25** on every sector (required by the messenger library)
- **Paper** 1.20+ backends (Paper's bundled adventure is required for the
  display-name and skin injection)
- A reachable **NATS** server (https://nats.io) — one instance for all sectors
- TAB itself is optional (`softdepend`); if present, its formatting is picked up

The messenger library, the NATS client, [LiteCommands](https://github.com/Rollczi/LiteCommands)
(commands) and [PacketEvents](https://github.com/retrooper/packetevents) (packets)
are shaded into the jar (relocated under `dev.kubister11.tabsync.libs.*`); slf4j
and adventure are provided by Paper. No ProtocolLib or PacketEvents install
required on the servers.

## Build

```bash
./gradlew build
# -> build/libs/TAB-Sync-1.0.0.jar
```

Drop the jar in each sector's `plugins/` folder. The NATS client is shaded in.

## Configuration (`config.yml`)

| Key | Meaning |
|-----|---------|
| `nats.url` | NATS server, e.g. `nats://10.0.0.5:4222` (comma-separate for a cluster) |
| `nats.username` / `password` | optional auth |
| `sync.group` | sectors sharing a group are merged into one tablist |
| `sync.server-id` | unique per sector; blank = auto `sector-<port>` |
| `sync.heartbeat-seconds` | how often the full roster is rebroadcast |
| `sync.timeout-seconds` | silent sector -> its players are dropped |
| `tablist.use-display-name` | use TAB/prefix formatting instead of plain name |
| `tablist.show-skins` | show real skins for synced players |
| `tablist.sync-latency` | mirror real ping bars |

Give **every sector the same `sync.group`** and a **different `sync.server-id`**.

## Commands

Registered via LiteCommands (not declared in `plugin.yml`):

- `/tabsync status` — sectors seen, players synced, entries injected
- `/tabsync reload` — reconnect and reload config
- Permission: `tabsync.admin` (op)

## Formatting & sorting

- **Formatting** is captured from the actual `PLAYER_INFO_UPDATE` packet TAB (or
  vanilla) sends for each local player, so gradients/RGB/prefixes travel exactly
  as shown on the home sector — no config-string re-parsing.
- **Sorting** mirrors TAB's scoreboard sorting teams: the home sector reads each
  player's TAB team name (`SortingManager#getOriginalTeamName`) and the receiving
  sector re-creates that team (via team packets) so synced players interleave
  with local ones. Requires **TAB on every sector with the same sorting config**.
  Toggle with `tablist.sync-sorting`.

## ⚠️ Interaction with TAB

- **Turn OFF TAB's `layout` feature.** Layout takes over *all* tablist slots and
  will fight the injected entries. TAB's tablist **name formatting** is fine and
  is what supplies the synced display names.
- If you also enabled TAB's proxy **Global Playerlist**, don't — that's the
  proxy-side alternative to this plugin and the two would double up.
- Sorting reuses TAB's exact 16-char team names. A cross-sector name collision
  (two different players getting the same TAB team name on different sectors) can
  briefly reshuffle one entry until the next heartbeat — rare in practice.

## How it works

```
[Sector A] --publish FULL/ADD/REMOVE--> (subject tabsync.<group>.roster) <--subscribe-- [Sector B]
   ^                                                                                      |
   |------------------------- inject remote players via PacketEvents ---------------------|
```

Messages travel with `MessageScope.GLOBAL`; messenger resolves the subject as
`tabsync.<group>.roster`, so every sector sharing a group meets on one subject.
Payloads are serialized with Apache Fory (bundled by messenger).

- `HELLO` on startup asks every sector to rebroadcast its roster.
- `FULL` heartbeat every `heartbeat-seconds` keeps rosters fresh and self-heals
  after a NATS reconnect; sectors past `timeout-seconds` are pruned.
- Players physically on the local server are never injected (no duplicates), and
  a player switching sectors has their stale entry removed on join.

## Version notes

- Tablist packets are sent with PacketEvents 2.13.0 (modern 1.19.3+ player-info
  format); PacketEvents handles per-version encoding itself.
- Built for **Java 25** (`build.gradle.kts` -> `jvmToolchain(25)`) because the
  messenger library requires it.
