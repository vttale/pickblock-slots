# Development setup

How to get a working build/test environment for pickblock-slots on macOS.

## You do NOT need a JDK just to play

The Minecraft client ships with its own bundled Java runtime, so playing the
game (and running installed mods) needs no separate JDK. A JDK is required only
to **build** this mod from source. If all you want is to run a finished jar,
skip to "Installing the built mod".

## 1. Install a JDK 25

Minecraft 26.3 and 26.4.1 are built on **Java 25** (their servers require JDK
25), so build against 25 to match the runtime the client actually launches
with.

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

The Gradle wrapper is committed (`gradlew` + `gradle-wrapper.jar`, pinned to
Gradle 9.9.4, matching Fabric's 26.4.1 template), so no system Gradle install
is needed. Gradle 8.x cannot run on JDK 25, and Loom 1.20 needs Gradle 9.8+.
To regenerate: `./gradlew wrapper --gradle-version <version>`.

## 3. Build and test

There is one jar per Minecraft line; per-version settings live in
`versions/<mc>.properties`, selected with `-Pmc` (default `default_mc` in
gradle.properties):

    export JAVA_HOME=$(/usr/libexec/java_home -v 25)
    ./gradlew test                # 44 tests
    ./gradlew build -Pmc=26.3     # build/libs/pickblock-slots-<ver>+mc26.3.jar
    ./gradlew build               # 26.4.1 (plain 26.4 not supported)

Mod Menu and Cloth Config resolve from Modrinth's maven
(`maven.modrinth:<slug>:<version>`), which is reachable through the proxy;
their own mavens are not. (There is no `mappings` line in build.gradle: 26.x
ships de-obfuscated with official Mojang mappings, which Loom supplies
automatically. The full Loom plugin id `net.fabricmc.fabric-loom` is
required -- the legacy short `fabric-loom` id fails.)

## 4. Run the client

    ./gradlew runClient -Pmc=26.3   # or omit -Pmc for 26.4.1

Dev-client config is saved in `run/config/pickblock-slots.json` and worlds in
`run/saves/` (both git-ignored). Opening a world in a newer version converts
it one-way; copy the folder first if you need to go back.

## Installing the built mod (end users)

Drop the jar matching your Minecraft version into your `mods/` folder
alongside Fabric API (and, optionally, Mod Menu + Cloth Config for the config
UI). No JDK needed to run it.
