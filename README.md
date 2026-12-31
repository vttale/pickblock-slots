# Pick Block Slots

Vanilla Minecraft's Pick Block command sometimes removes items you
really want to keep in your hotbar.  This usually happens when you're
holding a tool, like your pickaxe.  It ends up swapping out your
bucket of water or your rockets, instead of the stack of building
blocks that you would have preferred it to swap.

Since the choice of which slot to use is made by the server, existing
bar-locking mods have (so far) not addressed the problem.

Pick Block Slots lets you choose which hotbar slots Pick Block is
allowed to use, handling the pick on the client side.  Your other
slots stay just as you have set them.

## Setup

> **Nothing is reserved by default.** Out of the box, Pick Block behaves
> exactly like vanilla. Choose your slots to turn the mod on.

In the Mod Menu config, the slots to use are set like picking pages in
a print dialog:

| Config    | Pick Block may use |
| --------- | ------------------ |
| `9`       | slot 9 only        |
| `7-9`     | slots 7, 8, 9      |
| `1-3,9`   | slots 1, 2, 3, 9   |
| *(empty)* | vanilla behavior   |

If you reserve more than one slot, the Ordering Policy decides which
one gets replaced:

- **Least Recently Used** (default): replaces the slot you picked into
  longest ago
- **Slot Order:** cycles through your reserved slots

Without Mod Menu, edit `config/pickblock-slots.json` by hand. Slots in that
file are numbered **0-8**, not 1-9.

## Install

Requires [Fabric Loader](https://fabricmc.net/use/) and
[Fabric API](https://modrinth.com/mod/fabric-api). For the in-game config
screen, also install [Mod Menu](https://modrinth.com/mod/modmenu) and
[Cloth Config](https://modrinth.com/mod/cloth-config) (optional, but
recommended).

| Minecraft      | Jar                          |
| -------------- | ---------------------------- |
| 26.3           | `pickblock-slots-*+mc26.3`   |
| 26.4.1         | `pickblock-slots-*+mc26.4.1` |

**Client-side only.** It works with any server, including vanilla, and
nothing needs to be installed on the server.

## Building

    export JAVA_HOME=/path/to/jdk-25
    ./gradlew build -Pmc=26.3   # or just ./gradlew build for 26.4.1

Jars land in `build/libs/`. See [SETUP.md](SETUP.md) for details.

## License

BSD-3-Clause. Written by David C Lawrence and Claude (Anthropic).
