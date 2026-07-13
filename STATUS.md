# pickblock-slots -- Build status & pickup notes

Snapshot of what's done, what's verified, and what's pending. Read this first
when resuming.

## What's done

- **DESIGN.md** -- full design, decisions locked (Q1 -> select-in-place for
  non-reserved hotbar hits; Q2 -> config option, LRU default).
- **Core logic (pure Java, no Minecraft):**
  - `logic/OrderingPolicy` -- LRU | SLOT_ORDER.
  - `logic/PickOutcome` -- SELECT_EXISTING | PLACE_INTO_RESERVED result
    object.
  - `logic/SlotChooser` -- the brain: case 1/2/3 decision, LRU + slot-order,
    config sanitization, LRU-preserving reconfigure.
  - `test/.../SlotChooserTest` -- ~18 unit tests covering all three cases,
    both policies, single/multi reserved slots, reconfigure, empty set,
    runtime policy change.
- **Scaffold:** `build.gradle`, `settings.gradle`, `gradle.properties`,
  `fabric.mod.json`, mixin config, `.gitignore`, `LICENSE` (MIT).
- **Per-mode config:** survival and creative each have their own reserved set
  and ordering policy (`config/ModeConfig`, `config/PickBlockConfig`). Client
  keeps one `SlotChooser` per mode so LRU history is independent; mixin selects
  via `chooser(boolean isCreative)`. Survival default `{9}`; creative default
  empty (vanilla).
- **Skeletons:** `client/PickBlockSlotsClient` (entrypoint + per-mode
  choosers), `mixin/MinecraftClientMixin` (injection plan + handler sketch, no
  bodies yet).

## Verified versions (from fabricmc.net, 26.2)

- minecraft_version = 26.2
- loader_version    = 0.19.3
- loom_version      = 1.17-SNAPSHOT
- fabric_api_version = 0.154.2+26.2

## PENDING / not verified -- do before first real build

1. **Yarn mappings** -- `gradle.properties` has
   `yarn_mappings=26.2+build.TODO`. meta.fabricmc.net returned no published
   yarn build for 26.2 at scaffold time. Get the real `26.2+build.N` and
   replace the placeholder. **Build will fail loudly until this is set**
   (intentional).
2. **26.2 method mappings for the mixin** -- verify each Yarn name/descriptor
   in `MinecraftClientMixin` before writing handler bodies:
   - `MinecraftClient#doItemPick`
   - `PlayerInventory#getSwappableHotbarSlot`
   - `ClientPlayerInteractionManager#pickFromInventory(int)`
   - creative path: `clickCreativeStack` (or 26.2 equivalent)
   - `ClickSlotC2SPacket`, `SlotActionType.SWAP` for the survival SWAP click
   - selected-slot field name (was `selectedSlot`)
3. **Optional deps** -- Mod Menu + Cloth Config versions for 26.2 (Modrinth).
   Repos + deps are commented out in `build.gradle`; config UI class not
   written.
4. **Toolchain on JDK 25** -- 26.2 bundles Java 25 (the 26.2 server requires
   JDK 25), so the build targets 25 (build.gradle `release = 25`, mixin
   `JAVA_25`, fabric.mod.json `java >=25`). Two things this ripples into and
   that MUST be confirmed on first build:
   - **Gradle version:** 8.x cannot run on JDK 25; needs Gradle 9.x. Wrapper
     is pinned to 9.1.0 as a best guess -- verify the real minimum.
   - **Loom / Mixin:** confirm Loom 1.17-SNAPSHOT and the Mixin in loader
     0.19.3 accept a `JAVA_25` compatibility level.

## Could NOT do in this environment (be honest)

- **No JDK / no Gradle on this machine** (the `java` on PATH is a corporate
  shim that only prints a message). So the project was **not compiled and
  tests were NOT run**. `SlotChooser` + tests are written to be correct by
  inspection; run `./gradlew test` once a real JDK 21 is installed to confirm.
- **`gradle/wrapper/gradle-wrapper.jar` is missing** -- the wrapper binary
  can't be generated without a Gradle install. `gradle-wrapper.properties` is
  in place; regenerate the jar with `gradle wrapper` (system Gradle) or copy
  from another Fabric project. Until then `./gradlew` won't run.

## Suggested pickup order

1. Install JDK 21 + get Gradle; run `gradle wrapper` to create the wrapper
   jar.
2. Fill in real `yarn_mappings`; run `./gradlew test` to green the core logic.
3. Verify the 26.2 mappings in item 2 above; write the two mixin handlers.
4. Launch `./gradlew runClient`; test the four pick scenarios in-game
   (creative, survival-in-hotbar, survival-in-inventory, non-reserved hotbar).
5. Add Cloth Config + Mod Menu UI; wire config persistence.
6. Polish metadata, icon, Modrinth listing.
