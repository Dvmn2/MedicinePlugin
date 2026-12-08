# MedicinePlugin

Paper plugin that tracks the physical condition of players: injuries (bleeding, torn wounds, gunshots, fractures, burns), illnesses (poisoning, infection), need meters (satiety, hydration, energy) and the unconscious state. It applies the consequences through PostEffectControlPlugin (screen effects), InventoryControlPlugin (slot locks) and GSit (crawling and lying), and sends the state to the client mod `Medicine`. Type: Paper plugin; companion mod: `Medicine`.

## Requirements
- Minecraft 1.21.11, Paper, Java 21
- Optional plugins (soft dependencies, each one only switches off its own feature when missing):
  - `PostEffectControlPlugin` >= 3.0.0: screen effects
  - `InventoryControlPlugin` >= 2.2.0: slot locks (needs the layer API of 2.2.0)
  - `GSit` 3.8.0: crawling and lying
- Companion mod `Medicine` >= 1.0.0 (optional; protocol 1)

## Build and run
The three partner APIs are `compileOnly` dependencies taken from `libs/*.jar`. `GSit-3_8_0.jar` is included; build the other two from their projects and copy the jars before building:

```bash
cp ../PostEffectControlPlugin/build/libs/PostEffectControlPlugin-3.0.0.jar libs/
cp ../InventoryControlPlugin/build/libs/InventoryControlPlugin-2.2.0.jar libs/
./gradlew build      # build/libs/MedicinePlugin-<version>.jar
./gradlew runServer  # Paper 1.21.11 test server
```

## Architecture
Package root: `net.dvmn2.medicineplugin`.

```text
MedicinePlugin           composition root, reloadAll()
MedicineSettings         record: settings, needs and unconscious sections of config.yml
MedicineManager          state of every player, 1 s tick, offline catch-up, conditions, needs, unconscious state
HealthSimulator          advances a PlayerHealth by a time span (online tick and offline catch-up)
EffectSync               applies the Aggregate: screen effects, attributes, potions, slot locks, pose
ClientSync               sends StatePacket to players that have the mod
TreatmentManager         timed use of treatment items and resuscitation
TreatmentItemFactory     creates and recognises treatment items
InjuryMapper             damage -> condition rules
MedicineApiImpl          implementation of the public API
PluginKeys               every NamespacedKey
Lang                     RU/EN MiniMessage messages
Permissions              permission node constants
api/                     MedicineApi, BodyPart, Need, ConditionView, ConditionResult, DownResult, 4 events
config/                  immutable registries: ConditionRegistry, TreatmentRegistry, InjuryRegistry, Definitions
model/                   Condition, PlayerHealth, Aggregate, PoseKind, StatePacket
storage/                 HealthStore, AtomicWriter
bridge/                  ScreenEffects, SlotLocks, Poses (+ NONE) and the PostEffect, Inventory and GSit bridges
listener/                PlayerListener, DamageListener, UnconsciousListener, NeedsListener, TreatmentListener, GSitListener
command/                 MedicineCommand
util/                    Wire
```

| Class | Responsibility |
|---|---|
| `MedicineManager` | owns `PlayerHealth` per UUID (online and offline), one task per second, save task, `apply`/`remove`/`cure`, `down`/`revive`/`penalize`/`hurt` |
| `HealthSimulator` | drains meters, derives meter-driven conditions, escalates, heals and spawns conditions, runs the bleed-out timer; hooks fire after the state list is replaced |
| `Aggregate` | pure function of `PlayerHealth` and the config: summed attribute changes, union of locks, strongest screen effect per name, required pose |
| `EffectSync` | applies only the difference to the previous `Aggregate`; the first call after a join applies everything |
| `bridge` | `Bridges` checks that a partner plugin is enabled before touching its classes; otherwise a no-op implementation is used |
| `HealthStore` | reads and writes `players.yml`; serialising on the main thread, file write asynchronous |

Threading:
- Everything except the `HealthStore` file write runs on the main thread. The registries and `MedicineSettings` are immutable and published through `volatile` fields of the plugin.
- The only static mutable state is the language in `Lang` (volatile).

Lifecycle:
1. Enable: `saveDefaultConfig`, parse settings and definitions, create the bridges and components, register listeners, the command and the API, then `MedicineManager.start` (load `players.yml`, start the tick and save tasks, take over online players) and `TreatmentManager.start`.
2. Disable: unregister the API, stop treatment sessions, `MedicineManager.shutdown` (cancel tasks, release online players, synchronous final save).
3. Reload (`/medicine reload`): re-read `config.yml`, swap settings and definitions, reschedule the save task, re-apply the state to every online player.

## Model
- A `Condition` is `(id, part, severity)` plus timers. A player has at most one condition per `(id, part)`; applying again keeps the higher severity.
- A condition definition has stages `1..N`. A stage sets health change per second, escalation and natural healing times, attribute changes, locked slots, a pose, vanilla potion effects and screen effects, optionally per body part.
- Conditions with `meter` follow a need meter (hunger, dehydration, exhaustion, well_fed). They are created, changed and removed by `HealthSimulator` on the `BODY` part, fire no events and cannot be applied or treated.
- `spawns` roll once when a condition reaches an age (an untreated wound becomes infected). The roll is remembered in `Condition.spawnedMask`.
- Unconscious state: lethal damage and lethal condition damage are replaced by it when `unconscious.enabled`. The player is held in the `LAY` pose, cannot act (see `UnconsciousListener`), loses bleed-out time from condition damage and hits, and dies when the time runs out. Another player revives with a `revives` item or empty hands (`cpr-seconds`).

## Public API
Package `net.dvmn2.medicineplugin.api`. Obtain the service on the main thread:

```java
MedicineApi api = Bukkit.getServicesManager().load(MedicineApi.class);
```

| Type | Purpose |
|---|---|
| `MedicineApi` | conditions, needs, the unconscious state and treatment items, by UUID (offline players are allowed where noted) |
| `BodyPart` | `HEAD`, `TORSO`, `LEFT_ARM`, `RIGHT_ARM`, `LEFT_LEG`, `RIGHT_LEG`, `BODY` |
| `Need` | `SATIETY`, `HYDRATION`, `ENERGY`; `MAX` is 100 |
| `ConditionResult` | `SUCCESS`, `UNCHANGED`, `UNKNOWN_CONDITION`, `INVALID_PART`, `METER_DRIVEN`, `IMMUNE`, `CANCELLED` |
| `DownResult` | `SUCCESS`, `ALREADY_DOWN`, `IMMUNE`, `CANCELLED` |
| `PlayerConditionApplyEvent` | cancellable, before a condition is added or raised; `Cause` `DAMAGE`, `SPAWN`, `API`, `COMMAND`; the severity can be changed |
| `PlayerConditionRemoveEvent` | after a removal; `Cause` `NATURAL`, `TREATMENT`, `API`, `COMMAND`, `DEATH` |
| `PlayerDownedEvent` | cancellable, before a player falls unconscious; `Cause` `DAMAGE`, `CONDITION`, `OFFLINE`, `API` |
| `PlayerRevivedEvent` | after a revive, with the reviver or `null` |

Rules:
- All methods MUST be called from the main thread.
- A weapon plugin applies a gunshot with `applyCondition(uuid, "gunshot", BodyPart.TORSO, 2)`; the config spawns the bleeding.
- `applyCondition` for an offline player changes the stored state; the effects are applied when the player joins.
- Players with `medicine.bypass` are immune: `applyCondition` returns `IMMUNE`, `down` returns `IMMUNE`.
- `down` and `revive` need an online player.

## Protocol
| Channel | Direction | Protocol | Format |
|---|---|---|---|
| `dvmn2:med_state` | S2C | 1 | `StatePacket` Javadoc |

Rules:
- The packet always carries the full state and replaces the previous one on the client. Identical packets are not repeated; the state is sent right after the client registers the channel.
- Any change of the wire format MUST increase `StatePacket.PROTOCOL`; a client that does not support the received protocol ignores the packet.
- A client has the mod if it registered the channel (`Player#getListeningPluginChannels`). There is no client-to-server packet.
- Condition names on the client come from the mod's language files by condition id; unknown ids are shown as the id.

## Data and files
| File | Format | Notes |
|---|---|---|
| `plugins/MedicinePlugin/config.yml` | YAML | settings, conditions, treatments, injuries; see `MODRINTH.md` |
| `plugins/MedicinePlugin/players.yml` | YAML, `version: 1` | state of every player that ever joined |

```yaml
version: 1
players:
  123e4567-e89b-12d3-a456-426614174000:
    satiety: 80.0
    hydration: 64.5
    energy: 70.2
    last-seen: 1700000000000        # epoch milliseconds; the base of the offline catch-up
    unconscious: false
    bleedout-seconds: 0.0
    effects: [vignette]              # screen effects this plugin granted; cleaned up on the next join
    conditions:
      - {id: bleeding, part: LEFT_ARM, severity: 1, age: 12.0, stage: 12.0, spawned: 0}
```

- Writes go to `players.yml.tmp` and are moved over the target atomically.
- Invalid entries are skipped with a warning when loading. Unknown fields are ignored; a newer `version` only logs a warning.
- A condition whose id is no longer in `config.yml` is dropped on the next simulation step.

## Conventions and constraints
- Offline time is simulated when the player joins, in steps of 5 seconds, at most `offline-max-hours`, scaled by `offline-progress-multiplier`. Damage over time is applied at once; it never kills: a player who would die joins unconscious, and one who was already unconscious keeps at least `offline-grace-seconds`.
- Creative and spectator players and players with `medicine.bypass` are not simulated; their conditions are frozen, their effects stay.
- Screen effects are granted without an end time and are tracked by name in `PlayerHealth.appliedEffects`. If an administrator grants the same effect name with PostEffectControlPlugin, the two replace each other. If this plugin is removed for good, remove the leftover effects with the commands of PostEffectControlPlugin.
- Attribute modifiers are transient (never saved with the player); slot locks are an InventoryControlPlugin layer with the source id `medicine`; GSit poses started by the plugin are the only ones it ever stops.
- `GSitListener` cancels GSit's stop events with a cancellable reason while a pose is required. It is registered only when GSit is enabled.
- Meters: the vanilla food bar mirrors satiety (`ceil(satiety / 5)`) when `replace-vanilla-hunger` is on; `FoodLevelChangeEvent` is cancelled for players.
- Treatment item names and lore are admin-written MiniMessage in `config.yml`, not `Lang`, because they live on the item.
- A totem of undying in a hand is used by vanilla instead of falling unconscious when `respect-totems` is on.
- Damage causes `VOID`, `KILL`, `SUICIDE` and `WORLD_BORDER` always kill, even an unconscious player.
- Death message of a bleed-out is rendered in the configured language (the console language when `auto`).
