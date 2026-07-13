# Development setup

How to get a working build/test environment for pickblock-slots on macOS.

## You do NOT need a JDK just to play

The Minecraft client ships with its own bundled Java runtime, so playing the
game (and running installed mods) needs no separate JDK. A JDK is required only
to **build** this mod from source. If all you want is to run a finished jar,
skip to "Installing the built mod".

## 1. Install a JDK 25

Minecraft 26.2 is built on **Java 25** (the 26.2 server requires JDK 25), so
build against 25 to match the runtime the client actually launches with.

    brew install openjdk@25

`openjdk@25` is keg-only, so Homebrew does not symlink it or put it on your
PATH automatically. It prints a `sudo ln -sfn ...` command that registers the
JDK under `/Library/Java/JavaVirtualMachines/` so the system Java tooling can
find it. Run that command, then confirm the JDK is registered:

    sudo ln -sfn /opt/homebrew/opt/openjdk@25/libexec/openjdk.jdk \
        /Library/Java/JavaVirtualMachines/openjdk-25.jdk
    /usr/libexec/java_home -v 25
    # prints e.g.
    # /opt/homebrew/Cellar/openjdk@25/25.0.3/libexec/openjdk.jdk/Contents/Home

### Point the build at JDK 25 without touching your global env

This machine's `java` is a corporate shim that only prints a message -- not a
real JDK -- and it stays first on PATH. That's fine: **Gradle uses `JAVA_HOME`,
not PATH**, so scope the JDK to this project by exporting `JAVA_HOME` in the
shell you build from:

    export JAVA_HOME=$(/usr/libexec/java_home -v 25)

Verify the JDK itself runs (bypasses the PATH question entirely):

    "$JAVA_HOME/bin/java" -version
    # -> openjdk version "25.0.3" ...

Plain `java --version` will still print the corporate shim message --
expected, and harmless for building, since Gradle keys off `JAVA_HOME`. Only if
you want `java` itself to resolve to 25 in the current shell do you need
(optional, session-only):

    export PATH="/opt/homebrew/opt/openjdk@25/bin:$PATH"

Do NOT run the `.zshrc` PATH line from Homebrew's caveats unless you want JDK
25 as your machine-wide default; the per-shell `JAVA_HOME` above keeps it
scoped to this project. (The `CPPFLAGS` caveat is only for compiling native C
against the JDK headers -- irrelevant here.)

## 2. Gradle: use the wrapper (with one first-time bootstrap)

Fabric projects are normally built with the **Gradle wrapper** -- the
`./gradlew` script that downloads the correct Gradle version on first run. You
would just type `./gradlew test`.

**Catch:** the wrapper needs a `gradle-wrapper.jar` binary that is not yet in
this repo (it could not be generated in the environment where the project was
scaffolded). So `./gradlew` will not work until that jar exists. Pick one:

- **Bootstrap once, then use the wrapper (recommended):**

      brew install gradle
      cd ~/proj/pickblock-slots
      gradle wrapper        # generates gradle/wrapper/gradle-wrapper.jar

  After that, `./gradlew ...` works and you may uninstall the system Gradle.

- **Skip the wrapper entirely:** keep `brew install gradle` and just run
  `gradle test` / `gradle build` directly.

**Gradle version matters on JDK 25:** Gradle 8.x cannot *run* on JDK 25; you
need Gradle 9.x. The wrapper is pinned to 9.1.0 as a best guess -- if the
system Gradle you install for bootstrapping is older than what JDK 25 needs,
it will say so plainly.

## 3. Run the tests

The pure-logic tests (SlotChooser, PickOutcome, per-mode config) need no
Minecraft and should pass first:

    ./gradlew test        # or: gradle test

Building the actual mod will still fail until the pending items in STATUS.md
are resolved -- notably the real Yarn mappings string in gradle.properties.

## 4. Run the client (once the mod builds)

    ./gradlew runClient

Then test the pick scenarios in-game per STATUS.md (creative,
survival-in-hotbar, survival-in-inventory, non-reserved hotbar).

## Installing the built mod (end users)

Once packaged, drop the built jar into your Minecraft `mods/` folder alongside
Fabric API (and, optionally, Mod Menu + Cloth Config for the config UI). No
JDK needed to run it.

## Still to confirm on first real build

See STATUS.md "PENDING". In particular: the Yarn mappings string, the JDK-25
toolchain ripples (exact Gradle minimum; Loom + Mixin `JAVA_25` support), and
the optional-dependency versions (Mod Menu, Cloth Config).
