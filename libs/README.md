# Local optional-dependency jars

The in-game config UI (Mod Menu integration + Cloth Config screen) depends on
two third-party mods. Their Maven repositories are unreachable in the current
dev environment (the proxy blocks DNS for `maven.terraformersmc.com` and
`maven.shedaniel.me`), so the build consumes them as **local jars from this
directory** via a `flatDir` repository (see `build.gradle`).

These jars are **not committed** (see `.gitignore`) -- they are third-party
binaries we don't redistribute. To build with the config UI, drop the matching
versions here:

- `modmenu-<modmenu_version>.jar`
- `cloth-config-<cloth_config_version>.jar`

The exact versions are pinned in `gradle.properties`
(`modmenu_version`, `cloth_config_version`); at time of writing:

- Mod Menu **20.0.1** -- https://modrinth.com/mod/modmenu
- Cloth Config **26.2.155** -- https://modrinth.com/mod/cloth-config

## Preferred alternative (unblocked network)

On a network without the DNS block, drop the local jars and use normal Maven
coordinates instead. In `build.gradle`, replace the `flatDir { dirs "libs" }`
repo with:

    maven { url = 'https://maven.terraformersmc.com/releases/' }
    maven { url = 'https://maven.shedaniel.me/' }

and the two local `implementation ":..."` lines with the real coordinates
(e.g. `com.terraformersmc:modmenu:<version>` and
`me.shedaniel.cloth:cloth-config-fabric:<version>`).

## Building without the config UI

If the jars are absent the config-UI classes won't compile. The mod's core
(pick logic, mixin) does not depend on them; a future task could split the
config UI into a source set that is only compiled when the jars are present.
