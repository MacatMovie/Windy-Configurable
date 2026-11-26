# Windy: Configurable - multi-loader / multi-version workspace

This workspace keeps all ten currently supported Windy build targets in one repository while sharing as much implementation as is safe across Minecraft versions and loaders.

## Supported targets

- Forge 1.20.1
- Fabric 1.20.1
- Fabric 1.21.1
- NeoForge 1.21.1
- Fabric 26.1.x (currently based on Minecraft 26.1.2)
- NeoForge 26.1.x (currently based on Minecraft 26.1.2)
- Fabric 26.2.x (currently based on Minecraft 26.2)
- NeoForge 26.2.x (currently based on Minecraft 26.2)
- Fabric 26.3.x (currently based on Minecraft 26.3)
- NeoForge 26.3.x (currently based on Minecraft 26.3)

## Build on Windows

The easiest way to build Windy is now through the root batch launchers:

- `Build-All.bat` - builds all 10 supported targets and collects release JARs into `dist/`.
- `Build-One.bat` - interactive single/multi-select builder. Enter one letter or several letters separated by commas (for example `E,F,I,J`). Full target folder names are also accepted for backwards compatibility.
- `Collect-Dist.bat` - rebuilds `dist/` from JARs that already exist in each target's `build/libs` folder without compiling anything.

`Build-All.bat -Clean` performs clean builds for every target. `Build-One.bat` also accepts `-Clean` as its second command-line argument, for example:

```bat
Build-One.bat E,F,I,J -Clean
```

Double-clicking `Build-One.bat` shows the target menu and lets you choose multiple versions in one run. Build logs are written to `logs/`, including `build-one-latest.log` and `build-all-latest.log` for easy troubleshooting.

The batch launchers call `scripts/build.ps1` internally for orchestration/logging. Each target still uses its own existing `gradlew.bat`, so the already-tested target-specific Gradle and Java requirements remain unchanged.

The older root `gradlew.bat` launcher is kept for backwards compatibility, so `gradlew.bat build` still works if you prefer it.

The target launchers currently use the Gradle installations under `C:\Gradle\`:

- Forge 1.20.1: Gradle 8.1.1 / Java 17
- Fabric 1.20.1: Gradle 9.5.1 / Java 21 runtime, Java 17 compilation target
- Fabric 1.21.1: Gradle 9.5.1 / Java 21
- NeoForge 1.21.1: Gradle 8.14.4 / Java 21
- Fabric 26.1.x: Gradle 9.5.1 / Java 25
- NeoForge 26.1.x: Gradle 9.2.1 / Java 25
- Fabric 26.2.x: Gradle 9.5.1 / Java 25
- NeoForge 26.2.x: Gradle 9.2.1 / Java 25
- Fabric 26.3.x: Gradle 9.5.1 / Java 25
- NeoForge 26.3.x: Gradle 9.2.1 / Java 25

Forge 1.20.1 intentionally stays on Gradle 8.1.1 for ForgeGradle 6.x compatibility.

## Version bump

The mod version is centralized. Change this once in the root `gradle.properties`:

    mod_version=1.2.1.1

All ten targets read that same value.

## Source layout

`shared/resources/` contains assets used by every target.

`shared/java/mc1x-common/` contains logic shared by the 1.20.1 and 1.21.1 implementations.

`shared/java/mc1201/` and `shared/java/mc1211/` contain the Minecraft-version-specific 1.x config screens.

`shared/java/fabric/` contains Fabric code shared between Fabric 1.20.1 and 1.21.1.

`shared/java/neoforge/` contains NeoForge particle registration code shared where the NeoForge APIs allow it.

`shared/java/mc26-common/` contains 26.x config and particle behavior shared across Fabric and NeoForge.

`shared/java/mc261/` contains the 26.1 config-screen compatibility layer.

`shared/java/mc262plus/` contains the 26.2 config-screen compatibility layer, including Mojang's newer `Minecraft.gui` screen API.

`shared/java/mc263/` contains the 26.3 config-screen compatibility layer. Minecraft 26.3 handles the background stratum before `extractRenderState`, so this version deliberately does not request the screen background/blur a second time.

`shared/java/mc26-fabric/` contains Fabric 26.x initialization, tick integration, particle registration, and Mod Menu integration.

`shared/java/mc26-neoforge/` contains the NeoForge 26.x tick integration.

`targets/` contains loader/version-specific entrypoints, metadata, Gradle configuration, and compatibility code that should not be generalized unnecessarily.

## Maintenance rule

Prefer editing the most shared source that applies to the change. Do not copy a shared class back into individual target folders unless that target genuinely needs a different implementation.

The 26.x targets intentionally have small compatibility layers where Mojang or loader APIs differ. This keeps the known-working behavior shared without filling the codebase with preprocessor conditionals.

The NeoForge 26.3 target currently uses a beta NeoForge build because that is the available 26.3 line at the time this workspace was prepared. Expect that dependency to be bumped as NeoForge publishes newer 26.3 builds.

### Config-screen rendering compatibility

The 26.1/26.2/26.3 screens leave the background stratum to vanilla and submit Windy labels after the normal screen state, preventing duplicate blur requests. Fabric 1.21.1 uses a small loader-specific screen variant so its labels are drawn after Fabric's background pass and remain sharp.
