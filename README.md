# TabStyle

A client-side Fabric mod that lets you design how your name looks in the tab list, above your head and in chat. Pick a ready-made look or build your own in a live menu.

Without anything else, only you see your design. Turn on **online name tags** and other TabStyle players see it too, and you see theirs.

## Features

- **Colors:** one color, gradients with several stops, or rainbow
- **Letters and style:** small caps, wide letters, different fonts, bold, italic, lines, shadows and outlines
- **Name:** show a different name, and add text or symbols before and after it
- **Background:** box, rounded box, glow or fade
- **Effects:** Flow, Breathe, Shimmer, Twinkle, Glitch, Wave, Bounce, Shake and sparkles
- Ready-made looks, your own saved looks, and short codes to share them
- **Surprise me** with locks: keep your colors, for example, and shuffle the rest
- **Friends:** paste a friend's code and see their name in their look
- **Online name tags:** see the looks of other TabStyle players, and show them yours. One switch for both
- **Servers:** a look of its own for a server, which switches on by itself when you join
- **Accounts:** every Minecraft account keeps its own look
- English, German, French, Spanish and Polish

## Online name tags

They are off until you turn them on. The menu asks once, and the switch is on the Friends page.

While they are on, TabStyle sends this to its online service:

- your account ID and your look, including the shown name and your own words
- the account IDs of the players in your tab list, to ask for their looks. These are not stored
- a proof that the account is yours: Mojang's certificate of your public chat key, and a signature. Your login is only ever sent to Mojang

Looks you made for a single server are not sent. When you turn the switch off, your look is deleted from the service.

Names and words are not filtered. Looks refresh every five minutes at most, and when a player joins. If the service cannot be reached, everything else keeps working.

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

The automatic game test exists for `v1_21` and `v26`. It can also try the online part, see `service/test/local.js`.

The online service has its own tests and is put online with:

    cd service
    npm install
    npm test
    npm run deploy

`npm run deploy` needs a sign-in to the Cloudflare account that owns it. https://tabstyle.relaxocape.workers.dev/v1/status shows whether the service is fine.

## Project layout

- `common`: colors, effects, saving, share codes and the menu, shared by every version
- `v1_8`, `v1_21`, `v26`: the code that connects TabStyle to each Minecraft version
- `v1_8/ornithe`: name mappings used to make the Ornithe copy of the 1.8.9 part
- `service`: the online service, a Cloudflare Worker with a D1 database
- `version.txt`: the mod version

## Support

If you like TabStyle, you can [buy me a coffee](https://buymeacoffee.com/tabstyle).

## License

TabStyle is released under the [MIT License](LICENSE).

The mapping files in `v1_8/ornithe` come from [Legacy Fabric](https://github.com/Legacy-Fabric/Legacy-Intermediaries) and [Ornithe's Calamus](https://github.com/OrnitheMC/calamus), both under CC0 1.0.

TabStyle is not affiliated with Mojang or Microsoft.
