# Pick Block Slots

**Pick Block that stays in its lane.**

You've set up your hotbar just how you like it: sword in 1, pickaxe in 2,
food in 8, rockets in 9. Then you middle-click a block and vanilla Pick
Block drops it right on top of your rockets.

Pick Block Slots lets you choose which hotbar slots Pick Block is allowed to
use. Everything else stays exactly where you put it.

## How it works

When you pick a block or entity:

- **Already in your hotbar?** Your hand switches to it. Nothing moves.
- **In your inventory?** It's swapped into one of your reserved slots.
- **Creative, and you don't have it?** A fresh one goes into a reserved slot.
- **Survival, and you don't have it?** Nothing happens, same as vanilla.

It also tidies up after itself:

- **Your items are kept.** Whatever was in the reserved slot moves to your
  inventory instead of being destroyed (unless your inventory is completely
  full, same as vanilla).
- **No duplicate stacks.** Picking something you already carry pulls that
  stack. In creative, the displaced item joins a matching stack if there's
  room.
- **Smallest stack first.** If you carry several stacks of an item, the
  smallest one comes to the hotbar, freeing up inventory space sooner.
- **Ctrl+Pick works.** In creative, Ctrl+Pick on a chest or shulker box keeps
  its contents and still goes into a reserved slot.

## Setup

> **Nothing is reserved by default.** Out of the box, Pick Block behaves
> exactly like vanilla. Choose your slots to turn the mod on.

Open the config through **Mod Menu > Pick Block Slots**. Survival and
Creative are set up separately, since most people use their hotbar
differently in each.

**Reserved slots.** These are the hotbar slots (1-9) Pick Block may use,
written like a print dialog's page range:

| You type  | Pick Block may use |
| --------- | ------------------ |
| `9`       | slot 9 only        |
| `7-9`     | slots 7, 8, 9      |
| `1-3,9`   | slots 1, 2, 3, 9   |
| *(empty)* | vanilla behavior   |

**Ordering policy.** If you reserve more than one slot, this decides which
one gets replaced:

- **Least Recently Used** (default): replaces the slot you picked into
  longest ago, so your recent picks stick around.
- **Slot Order:** cycles through your reserved slots from low to high.

Without Mod Menu, edit `config/pickblock-slots.json` by hand. Slots in that
file are numbered **0-8**, not 1-9.

## Install

Requires [Fabric Loader](https://fabricmc.net/use/) and
[Fabric API](https://modrinth.com/mod/fabric-api). For the in-game config
screen, also install [Mod Menu](https://modrinth.com/mod/modmenu) and
[Cloth Config](https://modrinth.com/mod/cloth-config) (optional, but
recommended).

| Minecraft      | Jar                        |
| -------------- | -------------------------- |
| 26.3           | `pickblock-slots-*+mc26.3` |
| 26.4, 26.4.1   | `pickblock-slots-*+mc26.4` |

**Client-side only.** It works on any server, including vanilla, and
nothing needs to be installed on the server.

## Good to know

- Your hand's current slot doesn't affect where a pick goes. Only your
  reserved slots matter.
- Least Recently Used tracks picks within a play session. After a restart,
  the highest reserved slot is filled first.

## Building

    export JAVA_HOME=/path/to/jdk-25
    ./gradlew build -Pmc=26.3   # or just ./gradlew build for 26.4

Jars land in `build/libs/`. See [SETUP.md](SETUP.md) for details.

## License

BSD-3-Clause. Written by David C Lawrence and Claude (Anthropic).
