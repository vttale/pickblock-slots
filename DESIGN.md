# pickblock-slots -- Design

A client-side Fabric mod for Minecraft (Java) 26.2 that constrains Pick Block
to a user-configured set of **reserved hotbar slots**, so it never clobbers
slots you dedicate to other things (food, rockets, tools, etc.).

## Problem

Vanilla Pick Block picks a destination hotbar slot on its own via
`getSwappableHotbarSlot()`, which prefers empty slots and avoids replacing
tools. In practice, when you're holding a tool it dumps the picked block onto
whatever other slot it likes -- routinely stomping slots the player
intentionally reserves for food, rockets, etc. Bar-locking mods try to *block*
slots; that fights the mechanic instead of steering it, and none behave quite
right.

## Goal

Let the user configure **one or more** hotbar slots that Pick Block is allowed
to use. No matter which slot is currently active, Pick Block places the picked
item into a reserved slot and makes that the active hand. With a single
reserved slot this is the everyday case; multiple reserved slots act as an
N-deep pick buffer.

## Scope

- **Loader:** Fabric.
- **Side:** Client-only. No server component, works on any vanilla server
  (see "Server nuance" for why, and how we stay client-only).
- **Config:** Mod Menu + Cloth Config dependency is acceptable.
- **Target:** Minecraft (Java) 26.2, which uses official Mojang mappings
  (MojMap) -- Yarn is discontinued and there is no intermediary namespace.
  The method names in the sections below are written in the *old Yarn* style
  for historical continuity; the verified MojMap equivalents (read from the
  26.2 client jar) live in the mapping table in `MinecraftClientMixin` and in
  STATUS.md. The design's *approach* still holds; only the names changed.

## Behavior

The reserved set is configured separately per game mode (see Configuration);
the logic below applies to whichever set is active for the player's current
mode. Given that configured set `R` of reserved hotbar slot indices (0-8
internally, shown as 1-9 in the UI):

1. **Picked item already sits in a reserved slot** -> select that slot. No
   churn.
2. **Picked item already sits in a non-reserved hotbar slot** -> just switch
   the active hand to that slot. Touch nothing else. (Decision Q1 -> (a):
   respects intentional placements, never clobbers.)
3. **Picked item is elsewhere (inventory) or creative** -> place it into the
   next reserved slot per the ordering policy, and make that slot active.

### Reserved-slot selection ordering (config option)

When case 3 needs to choose *which* reserved slot to overwrite:

- **LRU (default):** overwrite the least-recently-used reserved slot. Best when
  you want the freshest N picks to survive.
- **Slot order:** rotate through reserved slots in ascending index order.

For the common single-reserved-slot case the two are identical. They only
diverge after multiple reserved slots exist and/or the player manually edits a
reserved slot. Exposed as a mod option because it's a genuine toss-up per user.

## Server nuance (and why we remain client-only)

Pick Block resolves differently depending on context:

- **Creative:** resolved entirely client-side
  (`doItemPick` -> `addPickBlock` -> `clickCreativeStack`). Fully ours.
- **Survival, item already in hotbar:** client just changes the selected slot.
  Ours.
- **Survival, item in inventory but not hotbar:** vanilla sends
  `PickFromInventoryC2SPacket` carrying only the *source* slot; the **server**
  chooses the destination via its own `getSwappableHotbarSlot()`. A client
  mixin that only rewrites client-side slot preference is therefore ignored
  here.

**Fix (still 100% client-only):** don't use vanilla's pick packet for case 3 in
survival. Perform the move as a normal hotbar swap -- a `ClickSlotC2SPacket`
with `SlotActionType.SWAP` and `button = <reserved hotbar index>`. This is the
identical protocol to hovering an item and pressing a number key, so any
vanilla server validates it normally. No server-side mod needed.

## Injection approach (mixins)

Prefer surgical redirects over reimplementing `doItemPick` (which is fragile
across versions):

- Redirect the `getSwappableHotbarSlot()` call inside `addPickBlock` to return
  our chosen reserved slot -> fixes creative + hotbar cases.
- Redirect/replace the `interactionManager.pickFromInventory(i)` call to run
  our SWAP logic -> fixes the survival-from-inventory case.

Keep the reserved-slot decision logic in one place (a small `SlotPolicy`
helper) so both mixins call the same chooser and the LRU/slot-order option
lives in one spot.

## Configuration (Mod Menu + Cloth Config)

Settings are split **per game mode** (survival and creative), because the user
reserves different slots in each: survival typically dedicates several slots
(pickaxe, food, rockets), while creative usually needs few or none. Each mode
has its own reserved set and ordering policy, and each keeps its own LRU
rotation state at runtime.

Per mode:

- **Reserved slots:** the set of hotbar slots Pick Block may use (UI: 1-9). An
  empty set means Pick Block behaves like vanilla for that mode.
  - Survival default: `{9}` (single slot, matches the primary use case).
  - Creative default: empty (vanilla behavior).
- **Ordering policy:** LRU (default) | Slot order.
- (Possible later) per-slot behavior toggles; keep v1 minimal.

## Open items

Most scaffold-time unknowns are now resolved; see STATUS.md for the live list.
Remaining design-level items:

- **Mixin injection points for 26.2.** The pick flow changed shape: it now
  runs through `Minecraft.pickBlockOrEntity()` and
  `MultiPlayerGameMode.handlePickItemFromBlock/Entity`, with
  `Inventory.getSuitableHotbarSlot()` as the vanilla slot chooser and
  `ServerboundPickItemFrom{Block,Entity}Packet` on the wire. Re-derive the
  redirects against these (table in `MinecraftClientMixin`).
- **LRU state:** tracked in-memory per session; decide whether to persist.
- Resolved: toolchain (JDK 25 / Gradle 9.6.1 / Loom 1.17-SNAPSHOT), mappings
  (MojMap, no mappings line), and optional-dep versions (Mod Menu 20.0.1,
  Cloth Config 26.2.155). See STATUS.md.

## Publishing (Modrinth)

Intended for public release, so: clear config labels/tooltips, sensible
defaults, license (TBD -- BSD or MIT), and standard fabric.mod.json metadata.

## Credits

Code and design developed in collaboration with Claude Opus 4.8 (Anthropic),
working from the mod concept and requirements set by the project author. The
same attribution should carry into the eventual README when the mod is
packaged for release.
