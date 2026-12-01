<p align="center">
  <img src="branding/create-adapted-mod-icon.png" alt="Create: Adapted logo" width="256">
</p>

<p align="center">
  <a href="https://github.com/AlexSensey/create-adapted/releases/latest"><img src="https://img.shields.io/github/v/release/AlexSensey/create-adapted?logo=github&label=release&cacheSeconds=60" alt="Latest release"></a>
  <a href="https://github.com/AlexSensey/create-adapted/releases"><img src="https://img.shields.io/github/downloads/AlexSensey/create-adapted/total?logo=github&label=downloads&cacheSeconds=60" alt="GitHub downloads"></a>
  <img src="https://img.shields.io/badge/Minecraft-26.3-62b47a" alt="Minecraft 26.3">
  <img src="https://img.shields.io/badge/NeoForge-26.3-orange" alt="NeoForge 26.3">
</p>

# Create: Adapted

Create: Adapted is an unofficial NeoForge adaptation of Create for newer
Minecraft versions. It brings Create's mechanical automation, kinetic systems,
moving contraptions, processing machines, trains, tools, and decorative blocks
to versions not yet supported by the original project.

> [!IMPORTANT]
> This is an experimental community adaptation. It is not affiliated with or
> endorsed by the original Create development team. Back up important worlds
> before installing or updating it.

## Compatibility

- NeoForge 26.3.0.118 or newer in the 26.3 series
- Minecraft 26.3 and Java 25
- Official Create 6.0.10 for Minecraft 1.21.1 supplies client assets.
- JEI integration is optional.

Compatibility with every third-party mod is not guaranteed. Mods that
directly integrate with Create, Flywheel, Registrate, Ponder, or Create's
internal APIs may require separate updates.

## Check compatibility before downloading

Different Create: Adapted releases may target different Minecraft, NeoForge,
JEI, or external asset versions. Always check the release notes and changelog
of the specific file before installing or updating it.

Compatibility information for the newest release does not automatically apply
to older files.

## Installation

1. Install NeoForge 26.3.0.118 or newer in the 26.3 series.
2. Download the appropriate Create: Adapted jar from
   [GitHub Releases](https://github.com/AlexSensey/create-adapted/releases/latest)
   or [CurseForge](https://www.curseforge.com/minecraft/mc-mods/create-adapted),
   then put it in the game instance's `mods` folder.
3. Download [official Create 6.0.10 for Minecraft 1.21.1](https://modrinth.com/mod/create/version/6.0.10%2Bmc1.21.1).
4. Put the official jar in `<game directory>/config/create-adapted/external-assets/`
   and start the game. Existing `<game directory>/create_original/` folders also work.

Do **not** put the original Create jar in `mods`. Both jars use the
`create` mod id, so doing that would cause a duplicate-mod conflict.

The adapted Flywheel, Ponder, Catnip, and Registrate libraries are embedded.
No separate library downloads are required. JEI is optional and the game can
start without it.

## External assets and licensing

This public repository and its release jar do not redistribute Create's
original textures, models, sounds, fonts, or artwork. The upstream project
marks those assets All Rights Reserved.

At runtime, the client mounts resources from the compatible official Create
jar supplied by the player. The original jar's program code is not added to the mod
classpath and is not executed. Only its resources are used.

The source code is available under the [MIT License](LICENSE.md). The original
Create copyright notice is retained. The external upstream artwork is not
covered by this repository's MIT license.

See [EXTERNAL_ASSETS.md](EXTERNAL_ASSETS.md) for the complete asset setup.

## Dedicated servers

A dedicated server needs only the Create: Adapted jar in its `mods` folder.
The official Create asset jar is client-side and is not required on the server.
Every connecting player must configure external assets on their client.

## Rendering

Create: Adapted includes its adapted Flywheel renderer for Create machinery,
contraptions, trains, and animated components.

## Building

```text
./gradlew build
./gradlew runGameTestServer
```

The GameTest task launches the packaged JAR and writes its report to
`build/gameTestServer/create-gametest-report.xml`.

The 26.3 port incorporates code and data changes from the official Create
development branch through [commit `37ea4afcf`](https://github.com/Creators-of-Create/Create/commit/37ea4afcfe5bf85875d4b0749798a45330070a1f).
Client artwork comes from the Create 6.0.10 release listed above.

The public jar task contains an asset allowlist. Only the adaptation's JSON
compatibility layer and original Create: Adapted branding are packaged.

## Reporting problems

Open an issue with:

- the latest game log;
- the installed mod list;
- exact NeoForge and JEI versions;
- steps that reproduce the problem.

Future updates will focus on wider mod compatibility, rendering and animation
fixes, optional integrations, and support for newer NeoForge and JEI versions.

## Support the project

If you would like to support the development, testing, and maintenance of
Create: Adapted, you can [donate through StreamElements](https://streamelements.com/bugsgify/tip).

Other donation options:

- **Bitcoin (BTC):** `13R6PfZET4WSoQMXFJorDLKPVmdCWRWQgb`
- **Ethereum (ERC-20):** `0xc96dd229eadb606a6e5485a8aa05dbd43f81b8fd`
- **USDT (TRC-20):** `TNdo4pTSRnhEgoJqjmPdzMySp1pwSr6VLF`
- **PayPal:** `AlexNeo2014@hotmail.com`

Please verify the selected cryptocurrency and network before sending a
payment. Transfers sent through an incompatible network may be permanently
lost.

Donations support this unofficial adaptation only. They do not provide access
to the original Create assets and are not connected to the official Create
development team.
