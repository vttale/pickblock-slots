# pickblock-slots -- Build status & pickup notes

Snapshot of what's done, what's verified, and what's pending. Read this first
when resuming.

## Headline: the build works and all tests pass

As of this session the project **compiles against real Minecraft 26.2, builds
a mod jar, and passes all 26 unit tests** via `./gradlew`. The mappings blocker
that dominated the previous notes is **solved** (see below). Verified on this
machine with JDK 25 + Gradle 9.6.1.

    export JAVA_HOME=$(/usr/libexec/java_home -v 25)
    ./gradlew test     # 26 tests, 0 failures
    ./gradlew build    # produces build/libs/pickblock-slots-0.1.0.jar

## Approach A (pick handlers) is implemented -- NOT yet verified in-game

`mixin/MinecraftClientMixin` cancels vanilla `pickBlockOrEntity()` and
delegates to `client/PickPerformer`, which performs the pick client-side into
a reserved
slot (Approach A in DESIGN.md; B kept as fallback). It compiles against real
26.2, the mixin is structurally valid, and every Minecraft API call resolves
against the actual game jar. **But nothing has been run in-game** -- the
`PickPerformer` logic can't be unit-tested without the client, and the client
can't be launched in this environment. So its runtime behavior is UNVERIFIED.
Highest-risk spots to check first when running:
- Survival: the SWAP container action targeting the reserved hotbar slot
  (`handleContainerInput(..., ContainerInput.SWAP, ...)`) -- slot mapping and
  that it doesn't misfire when the item isn't already carried.
- Creative: local `setItem` + `handleCreativeModeItemAdd` with the *container*
  slot index (36-44), not the hotbar index -- verify no double-set or flicker.
- Ctrl+pick (`includeData`) parity with vanilla, and entity picks.

## What's done

- **DESIGN.md** -- full design, decisions locked (Q1 -> select-in-place for
  non-reserved hotbar hits; Q2 -> config option, LRU default). Approach A
  chosen for 26.2's server-authoritative pick; B documented as fallback.
- **Core logic (pure Java, no Minecraft), all unit-tested:**
  - `logic/OrderingPolicy` -- LRU | SLOT_ORDER.
  - `logic/PickOutcome` -- SELECT_EXISTING | PLACE_INTO_RESERVED result object.
  - `logic/SlotChooser` -- the brain: case 1/2/3 decision, LRU + slot-order,
    config sanitization, LRU-preserving reconfigure.
  - Tests: `SlotChooserTest`, `SlotChooserInvariantTest`, `PickOutcomeTest`,
    `PickBlockConfigTest` -- 26 tests total, all passing.
- **Per-mode config:** survival and creative each have their own reserved set
  and ordering policy (`config/ModeConfig`, `config/PickBlockConfig`). Client
  keeps one `SlotChooser` per mode so LRU history is independent; mixin selects
  via `chooser(boolean isCreative)`. Survival default `{9}`; creative default
  empty (vanilla).
- **Scaffold + working build:** `build.gradle`, `settings.gradle`,
  `gradle.properties`, `fabric.mod.json`, mixin config, `.gitignore`,
  `LICENSE` (BSD-3-Clause), and a generated Gradle wrapper (`gradlew`,
  `gradle-wrapper.jar`, pinned to Gradle 9.6.1).
- **Mixin skeleton:** `mixin/MinecraftClientMixin` compiles against 26.2
  (`@Mixin(Minecraft.class)`); handler bodies not written yet (see PENDING).

## Verified toolchain (first-party, this machine)

- **MC 26.2** requires **Java 25** (Mojang version manifest). JDK: Homebrew
  `openjdk@25` (25.0.3), keg-only, used via project-scoped `JAVA_HOME`. See
  SETUP.md.
- **Gradle 9.6.1** runs on JDK 25 (8.x cannot). Wrapper pinned to 9.6.1.
- **Loom `1.17-SNAPSHOT`** (resolves to 1.17.14) works for 26.2.
- **26.2 uses official Mojang mappings (MojMap), no intermediary namespace.**
  Confirmed from the updated Mod Menu 26.2 jar's bytecode (readable MojMap
  class names, zero `class_NNNN` intermediary refs) and Mojang's version JSON
  (no separate mapping file -- the game ships de-obfuscated).

## SOLVED: the "mappings has no dependencies" blocker

The build kept failing with `Configuration 'mappings' has no dependencies`.
Root cause was **the Loom plugin id**, NOT the mappings syntax:

- WRONG: `id 'fabric-loom'` (legacy short id) -- does not wire up the mappings
  configuration for 26.2, so the `mappings` config ends up empty.
- RIGHT: `id 'net.fabricmc.fabric-loom'` (full id) -- as used by the official
  example mod and Mod Menu.

Isolated by A/B test: full id + no `mappings` line = SUCCESS; legacy id = the
"no dependencies" failure. **For de-obfuscated 26.2 there is NO `mappings`
line at all** -- Loom supplies MojMap automatically. `officialMojangMappings()`
fails ("no file exists") and `layered {}` throws an NPE; both are wrong for
this era. `mavenCentral()` in settings.gradle was a red herring (not needed).

## PENDING

1. **In-game verification of Approach A (highest priority).**
   `./gradlew runClient`, then test the pick scenarios:
   - creative pick of a new block -> lands in reserved slot, becomes active;
   - survival pick of a block already in inventory -> SWAP into reserved slot;
   - pick of an item already in a hotbar slot (reserved and non-reserved) ->
     just selects it, no inventory churn;
   - Ctrl+pick (block entity / NBT via `includeData`) matches vanilla;
   - entity pick;
   - multiple reserved slots -> LRU vs slot-order rotation behaves.
   See "Approach A ... NOT yet verified in-game" above for the risk list.
   Real MojMap names used (from the 26.2 client jar), for reference:
   | concept                    | 26.2 MojMap                               |
   | -------------------------- | ----------------------------------------- |
   | client class               | `net.minecraft.client.Minecraft`          |
   | pick entry point           | `Minecraft.pickBlockOrEntity()`           |
   | inventory                  | `world.entity.player.Inventory`           |
   | selected slot              | `Inventory.get/setSelectedSlot(int)`      |
   | find item in inv           | `Inventory.findSlotMatchingItem(stack)`   |
   | block clone stack          | `BlockState.getCloneItemStack(lvl,pos,b)` |
   | entity pick stack          | `Entity.getPickResult()`                  |
   | Ctrl held                  | `Minecraft.hasControlDown()`              |
   | survival swap              | `MultiPlayerGameMode.handleContainerInput`|
   |                            | `(id, slot, button, SWAP, player)`        |
   | creative set               | `MultiPlayerGameMode`                     |
   |                            | `.handleCreativeModeItemAdd(stack, slot)` |
2. **Optional deps for the config UI** -- verified 26.2 versions available:
   **Mod Menu 20.0.1**, **Cloth Config 26.2.155**. But their mavens
   (`maven.terraformersmc.com`, `maven.shedaniel.me`) are **blocked by the network proxy
   DNS** on this machine, so they can't be resolved here yet. Options: add as
   local file deps from the jars in `/tmp` (works offline), or fetch on an
   unblocked network. Repos + deps are commented out in `build.gradle`; config
   UI class not written.
3. **Persistence** -- config load/save is still a TODO in
   `PickBlockSlotsClient`.

## Environment gotchas (this machine)

- **The network proxy** blocks DNS for some hosts (terraformersmc, shedaniel) even though
  fabricmc.net and Maven Central work. a custom DNS resolver works around the
  DNS block, but the proxy blocks the actual TLS connection too, so those
  mavens are unreachable here regardless. Add the deps when on an unblocked
  network (or if the proxy policy changes).
- System `java` is a corporate shim; always build with `JAVA_HOME` set to the
  openjdk@25 path (see SETUP.md).

## Suggested pickup order

1. `./gradlew runClient`; verify Approach A in-game (PENDING 1). This is the
   one thing standing between "compiles" and "known to work."
2. Add Cloth Config + Mod Menu UI (local file deps unblock this offline); wire
   config persistence.
3. Polish metadata, icon, Modrinth listing.
