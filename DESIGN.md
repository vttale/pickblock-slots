# pickblock-slots -- Design

A client-side Fabric mod for Minecraft (Java) 26.3 / 26.4.1 that constrains
Pick Block to a user-configured set of **reserved hotbar slots**, so it never
clobbers slots you dedicate to other things (food, rockets, tools, etc.).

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
- **Target:** Minecraft (Java) 26.3 and 26.4.1 (originally developed on 26.2;
  the pick code is unchanged across 26.2-26.4.1), which use official Mojang
  mappings (MojMap) -- Yarn is discontinued and there is no intermediary
  namespace. The method names in the sections below are written in the *old
  Yarn* style for historical continuity; the verified MojMap equivalents (read
  from the 26.2 client jar) live in the mapping table in `MinecraftClientMixin`
  and in STATUS.md. The design's *approach* still holds; only the names
  changed.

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

**LRU tracks pick-block history only.** "Recently used" means recently filled
or selected *by pick block* -- manually changing the held slot (scroll wheel,
number keys) does NOT update the LRU order. This keeps the model simple ("which
reserved slot did pick block most recently touch") and avoids hooking the
manual hand-change path. Consequence: the next placement may overwrite a slot
you just manually selected. Considered and intentionally left as-is.

## Server nuance in 26.2 (verified from the client jar)

Pick Block was rearchitected to be **server-authoritative** in 26.2. The
client's `MultiPlayerGameMode.handlePickItemFromBlock(BlockPos, boolean)` (and
the entity variant) does nothing but send a
`ServerboundPickItemFromBlockPacket(pos, includeData)` -- just a block position
and a boolean. The **server** decides both which item is picked and which
hotbar slot it lands in. There is no longer a client-side
`getSuitableHotbarSlot()` call to redirect.

Consequence: the original plan (redirect the client's slot chooser) targets
code that no longer runs on the client. Note: this likely also explains why
older slot-locking mods stopped working -- e.g. **Pick Block Pro** advertised
"lock inventory slots to prevent the picker from switching or replacing the
item," but hasn't been updated past MC 1.21.3. The client/server split that
made that approach straightforward appears to have changed here. (We didn't
inspect their implementation; just noting the timeline fits.)

The server caring about exact slot positions is presumably about authoritative
inventory state / persistence across sessions and clients. A client/server API
that let the client *request* a destination slot would make this trivial, but
26.2 doesn't offer one.

## Approach A (chosen): intercept and self-serve the pick, client-side

Keep the "100% client-only, any vanilla server" guarantee by not relying on the
server's slot choice at all:

1. Intercept the pick at `Minecraft.pickBlockOrEntity()` (or the
   `handlePickItem*` calls) and cancel the vanilla packet path.
2. Compute the picked stack client-side via
   `Block.getCloneItemStack(level, pos, includeData)` (entity variant for
   entities). `includeData` follows the vanilla Ctrl+pick behavior.
3. Feed the current hotbar state to `SlotChooser` (per-mode) to get the target
   reserved slot, then realize the move with the same mechanics as before:
   - **Creative:** set the stack directly into the reserved slot
     (creative-set), then select it.
   - **Survival, stack already in inventory:** a normal hotbar swap
     (`ClickSlotC2SPacket` / SWAP into the reserved slot) -- identical protocol
     to hovering an item and pressing a number key, which any vanilla server
     validates.
   - **Already in a hotbar slot (reserved or not):** just select it
     (SlotChooser cases 1 and 2), no inventory mutation.

Keep the reserved-slot decision in one place (`SlotChooser`) so the LRU/slot-
order option lives in a single tested spot.

**Trade-off / watch-list:** A reimplements more of the pick behavior than a
one-method redirect, so there's more surface to match vanilla exactly
(NBT/`includeData` on Ctrl+pick, the "already in inventory" search, edge cases
around full inventories). If A proves finicky or diverges from vanilla feel,
fall back to Approach B.

## Approach B (fallback): let vanilla pick, then correct the slot

Let the vanilla server-side pick happen, then when the item lands in the
"wrong" hotbar slot, move it into a reserved slot with a follow-up inventory
action. Simpler to reason about, but reactive: may show a one-tick flicker as
the item appears in vanilla's slot then hops to the reserved one, and requires
reliably detecting "a pick just completed." Kept as a viable fallback if A's
extra surface causes trouble.

## Configuration (Mod Menu + Cloth Config)

Settings are split **per game mode** (survival and creative), because the user
reserves different slots in each: survival typically dedicates several slots
(pickaxe, food, rockets), while creative usually needs few or none. Each mode
has its own reserved set and ordering policy, and each keeps its own LRU
rotation state at runtime.

Per mode:

- **Reserved slots:** the set of hotbar slots Pick Block may use (UI: 1-9). An
  empty set means Pick Block behaves like vanilla for that mode.
  - Default for BOTH modes: empty (vanilla behavior). Players opt in; the mod
    doesn't presume anyone's hotbar layout. (Was survival `{9}` pre-release.)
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
- Resolved: toolchain (JDK 25 / Gradle 9.9.4 / Loom 1.20-SNAPSHOT), mappings
  (MojMap, no mappings line), and per-MC optional-dep versions in
  `versions/<mc>.properties`. See STATUS.md.

## Publishing (Modrinth)

Intended for public release, so: clear config labels/tooltips, sensible
defaults, license (TBD -- BSD or MIT), and standard fabric.mod.json metadata.

## Credits

Code and design developed in collaboration with Claude Opus 4.8 (Anthropic),
working from the mod concept and requirements set by the project author. The
same attribution should carry into the eventual README when the mod is
packaged for release.
