# pickblock-slots -- Build status & pickup notes

Snapshot of what's done, what's verified, and what's pending. Read this first
when resuming.

## >>> RESUME HERE (2026-12-30: 1.0 jars built for 26.3 + 26.4.1) <<<

**State: 1.0 released (tag v1.0); 26.4.1 jar tested in-game 2026-12-31.**
Feature-complete; verified in-game on 26.3 and 26.4 (2026-12-19) and in
daily use on 26.3. See "Release checklist" below.

**Targets: MC 26.3 and 26.4.1 (26.2 dropped; plain 26.4 deliberately
unsupported -- 26.4.1 is the security release).** One jar per line:

    export JAVA_HOME=$(/usr/libexec/java_home -v 25)
    ./gradlew build -Pmc=26.3   # build/libs/pickblock-slots-1.0+mc26.3.jar
    ./gradlew build             # default 26.4.1: ...-1.0+mc26.4.1.jar
    ./gradlew runClient -Pmc=26.3

- Per-version deps live in `versions/<mc>.properties`; fabric.mod.json's
  `minecraft` range is stamped from there (`~26.3` / `~26.4.1`).
- Toolchain matches Fabric's 26.4.1 template: Gradle 9.9.4, Loom
  1.20-SNAPSHOT (Loom 1.17 can't parse 26.4 metadata), loader 0.20.1.
- Mod Menu / Cloth Config come from Modrinth's maven (reachable through
  the proxy); `./libs` is no longer used. Mod Menu for 26.4 is RC-only so far.
- Both mixin targets (`Minecraft.pickBlockOrEntity`,
  `ClientPacketListener.handleSetHeldSlot`) have identical signatures in
  26.2/26.3/26.4/26.4.1.

### Behavior changes this session (all verified in-game)

- **Defaults are empty for both modes** (pure vanilla until the player opts
  in; was survival `9`). Config-screen **Reset** now resets to the real
  defaults (it used the current value, so it was permanently greyed out).
- **Creative re-pick uses the existing stack** from the main inventory
  (swap, like survival/vanilla) instead of conjuring a fresh copy -- stops
  stray duplicate stacks accumulating.
- **Creative displaced item merges** into a matching inventory stack with room
  before falling back to a free slot (overwrite only if inventory is full --
  matches vanilla).
- **Smallest stack first:** when several inventory stacks match, the smallest
  is pulled into the hotbar (both modes), like hand-refill mods.
- **Ctrl+pick data block (chest etc., creative):** defers to the server for
  contents, then moves into the reserved slot. If the server reports it
  already in a reserved slot, it stays put (fixed bouncing between reserved
  slots on repeated Ctrl+picks).
- **Ctrl+pick in survival is an ordinary pick** (server only copies data for
  creative); previously it left a stale pending request that could hijack a
  later held-slot update.

### In-game test log (2026-12-19)

26.3 (full run; world converted from the 26.2 test world): config screen
(edit, save, Reset, persistence across restart); creative normal pick, LRU
rotation, select-in-place for non-reserved hotbar hits; creative swap-from-
inventory, displaced-item merge, smallest-stack-first; Ctrl+pick chest
(contents preserved, flicker negligible, no bounce, pulled from inventory);
Ctrl+pick plain block; survival swap/rotation across 2-3,7, no-op for
uncarried items, Ctrl+pick of contents-chest = no-op (vanilla parity);
entity picks (spawn egg, armor stand, chest boat, minecart, item frame w/ and
w/o item) in creative + survival; creative full inventory = overwrite
(vanilla parity); empty reserved set = vanilla passthrough.

26.4 (abbreviated run, same world converted again): config persistence;
creative pick/LRU, swap-from-inventory, smallest-stack-first (16 of 48+16),
displaced merge (16 onto 48); entity pick; Ctrl+pick chest from inventory,
repeated Ctrl+pick stays put; survival swap/rotation.

### Known minor quirks (accepted)

- LRU history is in-memory: a fresh session fills the highest reserved slot
  first.
- Survival swaps don't merge the displaced item into a matching stack
  (item-conserving, never creates new stacks; merging would need extra
  simulated clicks).
- A contents-chest in a NON-reserved hotbar slot gets moved into a reserved
  slot on Ctrl+pick (plain items select in place).
- Creative Ctrl+pick of a data block with the hand on a reserved slot lands in
  that slot (vanilla's server picks it), not the LRU slot. Item-conserving.

### Future consideration: creative displaced item can land in the hotbar

Seen 2026-12-31 on 26.4.1 (single player, creative, empty hotbar, reserved
`6,8-9`): picks filled 9, 8, 6 as expected; the next picks displaced the
oak planks to hotbar slot 1 and the terracotta to slot 2, not the main
inventory. A later re-pick of oak planks just selected slot 1 (case 1:
already in the hotbar).

Cause: the displaced item goes to `Inventory.getFreeSlot()`
(`PickPerformer`, creative fresh-placement path), which returns the first
empty slot and scans the hotbar (0-8) before the main inventory. Vanilla
uses the same lookup, so this is vanilla parity; it only shows when the
hotbar has empty non-reserved slots.

Undecided whether to change it -- keeping recent blocks visible in the
hotbar may even be preferable, and there's no user feedback yet. If
changed: prefer a free main-inventory slot (9-35), falling back to the
hotbar only when the main inventory is full. No action for 1.0.

### Future consideration: Fabric API dependency is nominal

The mod's code uses no Fabric API modules -- only Fabric Loader
(`ClientModInitializer`, `FabricLoader`); mixins come from the loader.
`fabric.mod.json` still declares `"fabric-api": "*"`, so the game won't load
the mod without it. It could be dropped (also from build.gradle), leaving Mod
Menu (which needs several Fabric API modules) as the only reason to install
it; Cloth Config needs only the loader. Low priority: Fabric API is nearly
universal among players who'd use this mod.

### Release checklist

- [x] Multiplayer: 26.3 beta tested on the user's own server (2026-12-19),
      worked as intended with their personal config.
- [x] Fix the `github.com/TODO` placeholder in `fabric.mod.json`.
- [x] Version 1.0; 26.4 target retargeted to 26.4.1 (2026-12-30).
- [x] Mod icon (`assets/pickblock-slots/icon.png`, 512px): minecraft.wiki
      renders of smooth stone, stone bricks, spruce planks, bricks + diamond
      pickaxe (Mojang textures). Compositing script and sources live outside
      the repo in ~/proj/pickblock-slots-icon/.
- [x] Modrinth listing: both jars uploaded; submitted for moderation
      review 2026-12-31.

## MojMap name reference (verified against 26.2; unchanged in 26.3/26.4)

| concept                    | 26.2 MojMap                               |
| -------------------------- | ----------------------------------------- |
| client class               | `net.minecraft.client.Minecraft`          |
| pick entry point           | `Minecraft.pickBlockOrEntity()`           |
| inventory                  | `world.entity.player.Inventory`           |
| selected slot              | `Inventory.get/setSelectedSlot(int)`      |
| find item in inv           | `Inventory.findSlotMatchingItem(stack)`   |
| free slot / full check     | `Inventory.getFreeSlot()` (-1 if full)    |
| block clone stack          | `BlockState.getCloneItemStack(lvl,pos,b)` |
| has block entity           | `BlockState.hasBlockEntity()`             |
| entity pick stack          | `Entity.getPickResult()`                  |
| Ctrl held                  | `Minecraft.hasControlDown()`              |
| survival swap              | `MultiPlayerGameMode.handleContainerInput`|
|                            | `(id, slot, button, SWAP, player)`        |
| creative set               | `MultiPlayerGameMode`                     |
|                            | `.handleCreativeModeItemAdd(stack, slot)` |
| server pick response       | `ClientboundSetHeldSlotPacket.slot()`     |

## Environment gotchas (this machine)

- **The network proxy** blocks DNS for some hosts (terraformersmc,
  shedaniel) even though fabricmc.net and Maven Central work. A custom DNS
  resolver works around the DNS block, but the proxy blocks the actual TLS
  connection too, so those mavens are unreachable here regardless. (Moot now
  that deps come from Modrinth's maven.)
- System `java` is a corporate shim; always build with `JAVA_HOME` set to the
  openjdk@25 path (see SETUP.md).

## History (written against 26.2; kept for reference)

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
  via `chooser(boolean isCreative)`. Both modes default to
  empty (vanilla; players opt in).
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
