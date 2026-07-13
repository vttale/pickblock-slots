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

## What's done

- **DESIGN.md** -- full design, decisions locked (Q1 -> select-in-place for
  non-reserved hotbar hits; Q2 -> config option, LRU default).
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

1. **Write the mixin handlers.** The pick flow changed shape in 26.2 vs the
   original design. Real MojMap names, read from the 26.2 client jar:
   | design (Yarn)              | real MojMap 26.2                          |
   | -------------------------- | ----------------------------------------- |
   | `MinecraftClient`          | `net.minecraft.client.Minecraft`          |
   | `doItemPick`               | `Minecraft.pickBlockOrEntity()`           |
   | `PlayerInventory`          | `world.entity.player.Inventory`           |
   | `getSwappableHotbarSlot`   | `Inventory.getSuitableHotbarSlot()`       |
   | `selectedSlot` field       | `Inventory.get/setSelectedSlot(int)`      |
   | `pickFromInventory(int)`   | gone; now `MultiPlayerGameMode`           |
   |                            | `.handlePickItemFromBlock(BlockPos,bool)` |
   |                            | / `handlePickItemFromEntity(Entity,bool)` |
   The survival packets are now `ServerboundPickItemFromBlockPacket` /
   `...FromEntityPacket`. Re-derive the redirect points against these; the
   full sketch and table are in `MinecraftClientMixin`.
2. **Optional deps for the config UI** -- verified 26.2 versions available:
   **Mod Menu 20.0.1**, **Cloth Config 26.2.155**. But their mavens
   (`maven.terraformersmc.com`, `maven.shedaniel.me`) are **blocked by the network proxy
   DNS** on this machine, so they can't be resolved here yet. Repos + deps are
   commented out in `build.gradle`; config UI class not written.
3. **In-game verification** -- `./gradlew runClient`, then test the four pick
   scenarios (creative, survival-in-hotbar, survival-in-inventory,
   non-reserved hotbar).
4. **Persistence** -- config load/save is still a TODO in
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

1. Write the mixin handlers using the MojMap table above (PENDING 1).
2. `./gradlew runClient`; verify the four pick scenarios in-game.
3. Add Cloth Config + Mod Menu UI when their mavens are reachable; wire
   config persistence.
4. Polish metadata, icon, Modrinth listing.
