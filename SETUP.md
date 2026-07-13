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

## 2. Gradle: use the wrapper

The Gradle wrapper is already committed (`gradlew` + `gradle-wrapper.jar`,
pinned to Gradle 9.6.1), so no system Gradle install is needed -- just:

    export JAVA_HOME=$(/usr/libexec/java_home -v 25)
    ./gradlew test

Gradle 8.x cannot run on JDK 25; 9.x is required and 9.6.1 is confirmed
working here. If you ever need to regenerate the wrapper, `brew install gradle`
then `gradle wrapper --gradle-version 9.6.1`.

## 3. Run the tests

    ./gradlew test     # 26 tests, all passing
    ./gradlew build    # produces build/libs/pickblock-slots-0.1.0.jar

Both are confirmed green against real Minecraft 26.2. (There is no `mappings`
line in build.gradle: 26.2 ships de-obfuscated with official Mojang mappings,
which Loom supplies automatically. The one requirement is the full Loom plugin
id `net.fabricmc.fabric-loom` -- the legacy short `fabric-loom` id fails.)

## 4. Run the client (once handlers are written)

    ./gradlew runClient

Then test the pick scenarios in-game per STATUS.md (creative,
survival-in-hotbar, survival-in-inventory, non-reserved hotbar). Note the
mixin handler bodies are not written yet -- see STATUS.md PENDING.

## Installing the built mod (end users)

Once packaged, drop the built jar into your Minecraft `mods/` folder alongside
Fabric API (and, optionally, Mod Menu + Cloth Config for the config UI). No
JDK needed to run it.

## Still pending

See STATUS.md "PENDING": writing the mixin handlers (MojMap name table is
there), adding the optional config-UI deps (Mod Menu 20.0.1, Cloth Config
26.2.155 -- currently unreachable here due to proxy DNS blocking their
mavens), in-game verification, and config persistence.
