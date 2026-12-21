# TabStyle

A client-side Fabric mod that lets you design how your own name looks in the tab list and above your head. Pick a ready-made look or build your own in a live menu.

Only you see your design. Other players keep seeing what the server sends them.

## Features

- **Colors:** one color, gradients with several stops, or rainbow
- **Letters and style:** small caps, wide letters, different fonts, bold, italic, lines, shadows and outlines
- **Name:** show a different name, and add text or symbols before and after it
- **Background:** box, rounded box, glow or fade
- **Effects:** Flow, Breathe, Shimmer, Twinkle, Glitch, Wave, Bounce, Shake and sparkles
- Ready-made looks, your own saved looks, and short codes to share them
- English and German

## Supported versions

One jar works on all of these:

| Minecraft | Loader |
| --- | --- |
| 1.8.9 | Legacy Fabric, or Ornithe as used by OneClient |
| 1.21.11 | Fabric |
| 26.3 and newer 26.x | Fabric |

## Install

1. Install Fabric Loader. On 1.21.11 and 26.x, also install Fabric API. The J key and `/tabstyle` need it there.
2. Put the TabStyle jar in your `mods` folder.
3. In game, press **J** or type `/tabstyle`.

## Build

You need JDK 25 and an internet connection.

    ./gradlew build

The finished jar is `build/libs/tabstyle-<version>.jar`. On Windows, use `gradlew.bat build`.

To build one version part, or to start the real game and click through the menu automatically:

    ./gradlew -p v26 build
    ./gradlew -p v26 runClientGameTest

The automatic game test exists for `v1_21` and `v26`.

## Project layout

- `common`: colors, effects, saving, share codes and the menu, shared by every version
- `v1_8`, `v1_21`, `v26`: the code that connects TabStyle to each Minecraft version
- `v1_8/ornithe`: name mappings used to make the Ornithe copy of the 1.8.9 part
- `version.txt`: the mod version

## Support

If you like TabStyle, you can [buy me a coffee](https://buymeacoffee.com/tabstyle).

## License

TabStyle is released under the [MIT License](LICENSE).

The mapping files in `v1_8/ornithe` come from [Legacy Fabric](https://github.com/Legacy-Fabric/Legacy-Intermediaries) and [Ornithe's Calamus](https://github.com/OrnitheMC/calamus), both under CC0 1.0.

TabStyle is not affiliated with Mojang or Microsoft.
