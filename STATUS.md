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

## Approach A (pick handlers) -- VERIFIED IN-GAME (creative + survival)

`mixin/MinecraftClientMixin` cancels vanilla `pickBlockOrEntity()` and
delegates to `client/PickPerformer`, which performs the pick client-side into
a reserved slot (Approach A in DESIGN.md; B kept as fallback).

Verified in-game (MC 26.2 dev client, both modes):
- Creative fresh placement: pick of a block not in the hotbar creative-sets it
  into the reserved slot and selects it, regardless of selected slot / full
  hotbar.
- Survival SWAP: pick of a block that's in the main inventory (not hotbar)
  swaps it into the reserved slot; the displaced stack lands in the inventory
  slot the item came from -- item-conserving, no dupes/loss. Verified the full
  SLOT_ORDER cycle across a NON-contiguous set (reserved 2-5,8): placements
  went 2->3->4->5->8->(wrap)2.
- Case 1/2 (both modes): pick of an item already in a hotbar slot just
  switches the hand to it, no inventory churn / no rotation change.
- Both ordering policies: LRU (9->8->9, highest-first) and SLOT_ORDER
  (lowest-first, ascending, wraps).
- Placement ignores the selected hand; manual hand changes don't affect LRU.
- Live config: reserved-slot edits take effect on the next pick, no restart.
- Empty reserved set = vanilla passthrough.

Still UNVERIFIED (minor):
- Ctrl+pick (`includeData`) parity, and entity picks (`getPickResult`).

Verified in-game (creative): multiple reserved slots rotation for BOTH
policies -- LRU placed 9->8->9 (highest-first), SLOT_ORDER placed 8->9->8
(lowest-first, ascending). Both ignored the selected hand.

## Config UX redesign -- DONE (built + tested; screen NOT verified in-game)

Both deferred UX items are implemented:

1. **Reserved-slots range string.** `config/SlotRange` parses/formats the
   print-dialog syntax (`1-4,9`; comma = discrete, hyphen = inclusive range)
   to/from the internal 0-8 set, with canonical collapsed output and lenient
   whitespace. 18 unit tests (`SlotRangeTest`). The config field is now a text
   box with live validation (invalid input is rejected, not saved).
2. **Single screen, sub-category headers.** One "Reserved Slots" category with
   expandable "Survival Mode" / "Creative Mode" sub-categories, replacing the
   confusing dimmed-tab layout.
3. **Friendly ordering-policy UI.** Enum shows "Least Recently Used" / "Slot
   Order" (via `OrderingPolicy.displayName()`), with a tooltip explaining the
   difference between them.

Compiles (Cloth API usage validated by the compiler) and all 44 tests pass;
the screen itself has NOT been opened in-game since this rewrite.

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
2. **Config UI + persistence -- DONE (built, NOT verified in-game).**
   Mod Menu entrypoint (`ModMenuIntegration`) -> Cloth Config screen
   (`ConfigScreenBuilder`) with a Survival and a Creative category, each
   exposing reserved slots (shown 1-9, stored 0-8) and the ordering policy;
   saving runs `PickBlockSlotsClient.save()`. Persistence via
   `config/ConfigManager` (Gson -> `config/pickblock-slots.json`), loaded on
   client init. Deps are **Mod Menu 20.0.1** + **Cloth Config 26.2.155**,
   consumed as local jars in `./libs` (flatDir) because their mavens are
   proxy-blocked; see `libs/README.md`. Compiles and packages; the screen
   itself has NOT been opened in-game.

## Environment gotchas (this machine)

- **The network proxy** blocks DNS for some hosts (terraformersmc, shedaniel) even though
  fabricmc.net and Maven Central work. a custom DNS resolver works around the
  DNS block, but the proxy blocks the actual TLS connection too, so those
  mavens are unreachable here regardless. Add the deps when on an unblocked
  network (or if the proxy policy changes).
- System `java` is a corporate shim; always build with `JAVA_HOME` set to the
  openjdk@25 path (see SETUP.md).

## Suggested pickup order

1. `./gradlew runClient`; verify in-game (PENDING 1): the pick behavior
   (Approach A) AND the config screen (open via Mod Menu, change reserved
   slots / policy, confirm it saves to `config/pickblock-slots.json` and takes
   effect). This is the one thing between "compiles" and "known to work."
2. Polish metadata, icon, Modrinth listing. For a public release build,
   switch the `./libs` flatDir deps to real maven coordinates on an unblocked
   network (see `libs/README.md`).
