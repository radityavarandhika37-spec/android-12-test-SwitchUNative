<!-- SWITCHU: SwitchUNative's own README (Peanuts Native's is at https://github.com/igawa6/peanuts-native). peanuts/scripts/games_catalog.py finds no table markers here and leaves it alone. -->
<div align="center">

# SwitchUNative

<picture>
  <source media="(prefers-color-scheme: light)" srcset="switchu/media/banner-light.png">
  <img src="switchu/media/banner-dark.png" alt="SwitchUNative's mark in the middle of glass cubes and rings of lights, as on its shader screen" width="880">
</picture>

**Your Switch games on Android, natively: as fast as your device can run them, and the newest games first.**

**[Website](https://aidencantcode.github.io/SwitchUNative/)** · **[Download](https://github.com/aidencantcode/SwitchUNative/releases/latest)** · **[Compatibility](https://aidencantcode.github.io/SwitchUNative/compat/)**

<img src="switchu/media/home.jpg" alt="SwitchUNative's Home: Sifu selected, its hero art across the top, the games in glass frames over the Glow background, and the dock in glass" width="880">

</div>

SwitchUNative plays Switch games on Android as native ports: each supported game is rebuilt on your phone or handheld from your own copy and runs
directly on its CPU and GPU, with no emulator in between. It is built on [Peanuts Native](https://github.com/igawa6/peanuts-native) and adds a
home of its own: a carousel of your games under their hero art, a store page for every game, themes, glass that bends what is behind it, frosted
glass menus in game, and on-screen controls you lay out yourself.

You bring the games, the keys and the firmware, from your own console. SwitchUNative ships none of them.

## Highlights

<img src="switchu/media/save-states.jpg" alt="The Save states menu in My Little Puppy: slot 1 holds a state with its picture, date and size, and Load, Save and Delete buttons; slots 2 to 4 are empty" width="880">

*Save states in My Little Puppy: four slots for each game, each with its picture, time and size.*

- **Save states in every game.** Save the exact moment and go back to it, as in an emulator: Back, then *Save states*. Four slots for each game,
  each with its picture, time and size, and a bar while it saves or loads (a few seconds). A state still loads after the app or the device restarts,
  and **Delete** frees its space. Tested in The Legend of Zelda: Tears of the Kingdom, Dying Light, Kingdom Come: Deliverance, Sniper Elite 4, Sifu,
  Another Crab's Treasure, DREDGE, Undertale, DELTARUNE and My Little Puppy.
- **Fast forward up to 16x.** Skip the slow parts from the game menu or a shortcut. A game whose frames cannot keep up runs as fast as they
  allow, and the badge shows that speed. The sound stays on, and the game lowers its drawing resolution while it is fast instead of switching between
  docked and handheld, which many games answer with a pause.
- **More frames, fewer stutters.** Up to **120 fps** with display pacing in the games that allow it (DREDGE, My Little Puppy, The Wolf Among Us, Sniper
  Elite 4 and more), and game-side 45 fps limits lifted where they hold a game back. **Tears of the Kingdom holds 60 fps** in busy places such
  as Lookout Landing (about 50 before). Memory for new textures is made ready in the background, and a slowdown that built up over long sessions in
  every game is gone.
- **Shaders and effects drawn right.** In **Tears of the Kingdom**, the falling rain and the smoke of defeated enemies are back, shrine floors no longer
  flicker with dark triangles, and ambient occlusion is drawn in more detail without a crawling pattern. In **Sniper Elite 4**, the magenta
  textures are gone. Every game's shaders are prepared before it starts, behind a shader screen of its own, so a new effect never stops the game
  to compile.
- **Cheats built in.** The [switch-cheats-db](https://github.com/HamletDuFromage/switch-cheats-db) collection comes with the app and updates daily.
  Turn cheats on in the Quick menu, *Cheats*. Tears of the Kingdom 1.4.3 has 65 of them, 999,999 rupees included.
- **A performance overlay you can trust.** A MangoHUD-style overlay shows GPU time, CPU load and temperature, memory, battery, the frame rate, **1%
  lows** and a frame-time graph.
- **New games.** Ports that exist only here: My Little Puppy, Sniper Elite 4, Kingdom Come: Deliverance, Metroid Prime 4: Beyond, The Elder Scrolls V:
  Skyrim, Borderlands 3, DREDGE, Another Crab's Treasure, The Wolf Among Us Remastered and more ([below](#games-and-tweaks-in-switchunative)).

<img src="switchu/media/puppy-120fps.jpg" alt="My Little Puppy in play at 121 fps on an AYN Odin 3, the performance overlay in the corner" width="880">

*My Little Puppy at 121 fps (8.3 ms frames) on an AYN Odin 3.*

## Performance and bleeding-edge compatibility

These are SwitchUNative's two priorities, and every release is measured against them.

- **Performance first.** Games run above the Switch's own limits wherever the game allows it: display pacing with every frame-rate cap from 20 to
  **120 fps**, game-side frame limiters lifted where they hold a game back (Sniper Elite 4 at 90-110 fps, Kingdom Come: Deliverance at 66-67 instead of
  its 45, Sifu at 67-73 instead of 45), and fixes measured on real hardware (an AYN Odin 3, Adreno 830) with frame times, GPU time and 1% lows, never
  by feel. Where a game's speed is tied to its frame rate, it stays capped so it plays as designed.
- **Bleeding-edge compatibility.** SwitchUNative takes on the games nobody has brought up yet: big 3D titles on engines with no prior native port
  (Asura, CryEngine, id Tech 7, AnvilNext, Creation Engine, Retro's engine, Unreal, Unity, GameMaker). When a game needs something the host does not do
  yet (offline loopback sockets, a program restarting itself, command memory a game sizes for the Switch's own encoding), the fix goes into the host,
  gated so other games are untouched, and written so it can go back upstream.
- **Upstream, always.** It follows [Peanuts Native](https://github.com/igawa6/peanuts-native) closely, so every game and fix there arrives here too.

**Download:** the APK is on the [Releases](https://github.com/aidencantcode/SwitchUNative/releases) page. Since v0.1.0, SwitchUNative has its own
version numbers, and each release names the Peanuts Native version it is built on. The newest is
**v1.0.25 (Upstream Peanuts 0.1.10)**.
What changed in each: [CHANGELOG.md](CHANGELOG.md). It installs beside Peanuts Native (`dev.nxnative.android.switchu`), with its own games folder and saves.

## Home and themes

<table>
<tr>
<td><img src="switchu/media/home-shelf.jpg" alt="Home: Dying Light Platinum Edition selected, its art behind the glass"></td>
<td><img src="switchu/media/studio.jpg" alt="Studio's themes: Glow, Dawn, Cloud, Mint and more"></td>
</tr>
<tr>
<td align="center">Home</td>
<td align="center">Studio</td>
</tr>
<tr>
<td><img src="switchu/media/about.jpg" alt="Settings, About: the SwitchUNative mark, the version, and a carousel of the 170 supported games"></td>
<td><img src="switchu/media/home-portrait.jpg" alt="Home in portrait: the hero, larger tiles, the hints above the dock" height="300"></td>
</tr>
<tr>
<td align="center">About, with every supported game</td>
<td align="center">Home in portrait</td>
</tr>
</table>

- **Home**: the selected game's hero and logo across the top; a carousel (or a two-row shelf) of tiles in glass frames that spring under the focus, with a ring of glass in your highlight colours; your Wi-Fi, battery and time; a glass dock (Store, Studio, Builds, **+** to add a game, Settings); the pad's hints. A plays, X opens the store page, Y the game's menu. Tap **SwitchU** for the version.
- **Themes**: twelve presets (**Glow**, the default, and Dawn, Cloud, Mint, Aurora, Aero, Midnight, Ocean, Ribbons, Bubblegum, Sunset, Neon), each a background, its colours and an accent. Then any part of it: eight animated backgrounds (Glow's moving gradient waves, Dots, Aurora, Waves, Ribbons, Bubbles, Aero, Flow), fireflies drifting over them, or **your own picture, GIF or video**, dimmed as you like; the accent and highlight colours (swatches or a colour wheel); light or dark; your own font. The accent's gradient runs through the whole app, game menus included.
- **Intro**: glass panels over moving waves, the SwitchUNative mark turning to glass, then Home. A tap skips it; Studio turns it off.
- **Glass** on every panel: it bends what is behind its edges, with rainbow edges like a lens (a port of [liquidglass](https://github.com/ybouane/liquidglass)'s shader, Android 13 and newer). Studio › Glass: Glass, Tint or Solid colour, with Roughness (clear to matte), Refraction, Edge light and Rainbow edges.
- **Installing a game**: **+** on the dock: pick the game, its update and its DLC. The installer shows your files' version beside the one the game was tested with, in red on a mismatch, with **Build anyway**. While it builds, a rainbow ring fills round its tile and its art goes from black and white to colour.
- **Notifications**: a glass card with a glow that travels round the screen's edge when a build finishes, art arrives or a theme changes. Top or bottom, accent or rainbow glow, which glass, how long.

<img src="switchu/media/game-menu.jpg" alt="A game's menu in glass over its art: Play, Store page, Game settings, Build and files, Change the icon" width="880">

## In game

<img src="switchu/media/dredge-120fps.jpg" alt="DREDGE at 121 fps on an AYN Odin 3, the MangoHUD-style performance overlay in the corner" width="880">

*DREDGE at 121 fps (8.3 ms frames) on an AYN Odin 3, with the performance overlay.*

<table>
<tr>
<td><img src="switchu/media/ingame-menu.jpg" alt="The in-game menu and side panel in frosted glass over DREDGE"></td>
<td><img src="switchu/media/shader-screen.jpg" alt="The shader screen: glass cubes turning in a ring of lights over the Glow waves, the count under them"></td>
</tr>
<tr>
<td align="center">The game menu, frosted glass over the game</td>
<td align="center">Preparing shaders</td>
</tr>
<tr>
<td><img src="switchu/media/touch-controls.jpg" alt="DREDGE's title screen with the on-screen controls and an L+R combo button"></td>
<td><img src="switchu/media/controls-editor.jpg" alt="The controls editor: Buttons, This game, + Combo, Remove, Opacity, Reset, Done"></td>
</tr>
<tr>
<td align="center">On-screen controls</td>
<td align="center">Lay them out per game</td>
</tr>
</table>

- **The game menu** (Back, or the show/hide button): frosted, smoked glass with the game blurred behind it, a gradient ring on the focus. Pause, the quick menu (cheats, mods), **fast forward** (2x to 16x), save backups and button mapping; on the side, performance, display and controls.
- **Performance overlay**: MangoHUD's layout in the Unispace font: GPU time and driver, CPU load and temperature, memory, battery, frame rate and frame time, and a frame-time graph. Pill, Table and Classic styles stay in its settings.
- **On-screen controls**: a light touch of the accent on their rims and on a held button, opacity and size. **Edit the controls layout** moves and resizes a whole group or any single button, hides buttons, adds **combo buttons** that press several at once (L+R, A+B…), and keeps a layout for **this game only** or for every game.
- **Preparing shaders**: the first start on a new graphics driver prepares the game's shaders. Glass cubes turn in a ring of lights that fills as they are done (Studio › Background › Preview the shader screen shows it any time).

## A store page for every game

<table>
<tr>
<td><img src="switchu/media/store.jpg" alt="The Store's Featured page"></td>
</tr>
<tr>
<td><img src="switchu/media/store-page.jpg" alt="Kingdom Come: Deliverance Royal Edition's store page"></td>
<td><img src="switchu/media/store-page-screenshots.jpg" alt="A store page's description and screenshots"></td>
</tr>
</table>

- **The Store** lists every game this version plays: Featured, All games, Your library, Search.
- **Store pages**: hero and logo, icon, publisher, developer and release year, genres, the description, screenshots (tap for full screen), and Play, Game settings and Files.
- **Art, found by itself**: the store text and official pictures from [Nlib](https://api.nlib.cc) (TitleDB) by title ID; heroes, logos and icons from [SteamGridDB](https://www.steamgriddb.com); descriptions, screenshots and fan art from [TheGamesDB](https://thegamesdb.net) for games Nlib does not know. The last two use your own free API keys (Studio › Art sources).
- **Your own art**: change any game's icon, hero or logo (SteamGridDB's choices, the official one, or your own picture), and add your own screenshots.

## Games and tweaks in SwitchUNative

Everything Peanuts Native plays, SwitchUNative plays. On top of that:

| Game | What SwitchUNative did |
|---|---|
| **The Wolf Among Us Remastered** (`0100E000276F6000`) | A new profile: a reader for Telltale's archives (`.ttarch2`, `.t3fxpack`), so all 4,761 of its shaders build; **up to 120 fps** with display pacing (the game steps by measured time, checked against its own timeline at 60 and at 120) |
| **80's OVERDRIVE** (`01006B1011B9E000`) | Its profile, and the pause and results screens at full speed (a fix in the audio renderer) |
| **Disco Elysium - The Final Cut** (`01006C5015E84000`) | A new profile (Unity 2020.3); boots to its menu; **up to 120 fps** with display pacing |
| **Little Nightmares III** (`010066101A55A000`) | A new profile (Unreal Engine 4): its encrypted pak opened and its LZ4 shader archives decoded on the PC; boots to its title screen; **up to 120 fps** |
| **Sniper Elite 4** (`010007B010FCC000`) | A new profile (Asura, update 1.3 and its 13 add-ons). **Plays at 90-110 fps on an Odin 3** (cap 120). Its G-buffer setup is recorded once into a slot sized for the Switch's own command encoding; the host's larger commands overflowed it and the lighting lost its scene data after a few frames. Now the overflow stays in host memory. Unaligned vertex streams are repacked for Adreno |
| **Kingdom Come: Deliverance Royal Edition** (`0100650018FE0000`) | A reader for CryEngine's shader caches (CPCK, LZSS). **Plays at 66-67 fps on an Odin 3** (cap 90): loopback sockets inside the app so it boots offline, and its 45 fps present delay lifted with [FPSLocker-Warehouse](https://github.com/masagrator/FPSLocker-Warehouse)'s rows (thanks, masagrator) |
| **Sifu** (`01007B5017A12000`) | From Peanuts PR #1203 (NagaseKouichi). Plays; the game's own 45 fps limit lifted: **67-73 fps in play, up to 119** on an Odin 3 |
| **DELTARUNE** (`0100A0D022A68000`) and **Undertale** (`010080B00AD66000`) | GameMaker on the OpenGL front (Peanuts PRs #1202, #995, #1204). Both play at their own 30 fps; DELTARUNE's chapter select restarts the game, which the host now does |
| **DREDGE** (`01008CD0172D6000`) | A new profile (Unity 2021.3, update 1.5.3, four add-ons). Plays at caps of 60 and 120; an IL2CPP thunk the rewriter refused is now taken (a rule from Banana Native) |
| **The Legend of Zelda: Tears of the Kingdom** (`0100F2C0115B6000`) | **A steady 60 fps** at Lookout Landing (*Steady 60 fps*); falling rain and smoke drawn again (effect textures the game fills after it registers them); shrine floors without flicker (*Shrine floor fix*); sharper ambient occlusion without the crawling pattern; 65 cheats for 1.4.3 |
| **My Little Puppy** (`01005EB0269DE000`) | A new profile (Unity 2022.3, SDK 19): all 22,478 of its shaders built. **Plays at 120 fps on an Odin 3** (cap 120, display pacing); save states tested |
| **Another Crab's Treasure** (`0100A21017C42000`) | A new profile (Unity 2020.3, update 2.0.001.6): all 62,349 of its shaders read. Boots to its title screen at **121 fps** on an Odin 3 (cap 120); play past the title is still being checked |
| **The Elder Scrolls V: Skyrim** (`01000A10041EA000`) | A new profile and a reader for Bethesda's `.bsa` archives and `.fxp` shaders. Plays at a steady 60 fps on an Odin 3; up to 120, experimental |
| **Borderlands 3** (`01009970122E4000`) | A new profile (Unreal Engine 4, update 1.0.3 and six add-ons): Oodle shader archives decoded with ooz. Plays at 60 fps on an Odin 3 |
| **Metroid Prime 4: Beyond** (`010019A01E2F2000`) | A new profile (Retro's engine, as Metroid Prime Remastered): 248,405 shaders; **plays at 60 fps on an Odin 3**, every effect drawn; a 5-instruction patch fixes a crash during loads; capped at 60 (it steps once a frame: 120 ran it at double speed) |
| **Assassin's Creed The Rebel Collection** (`010044700DEB0000`) | A new profile: a reader for AnvilNext's `.forge` archives, so Black Flag's and Rogue's 147,601 shaders split. Black Flag plays at 60 fps; Rogue draws nothing yet. *On hold* |
| **DOOM Eternal** (`0100B1A00D8CE000`) | A new profile (id Tech 7, update 1.15, the campaign add-on). Plays at a steady 30 fps on an Odin 2; squares of wrong lighting remain. *On hold* |

<img src="switchu/media/wolf-120fps.jpg" alt="The Wolf Among Us Remastered's title screen at 121 fps on an AYN Odin 3" width="880">

*The Wolf Among Us Remastered at 121 fps (8.2 ms frames) on an AYN Odin 3, Qualcomm's driver.*

<img src="switchu/media/metroid-cinematic-60fps.jpg" alt="Metroid Prime 4: Beyond's opening cinematic at a locked 60 fps on an AYN Odin 3" width="880">

*Metroid Prime 4: Beyond's opening cinematic at a locked 60 fps on an AYN Odin 3 (Turnip).*

<img src="switchu/media/metroid-title-60fps.jpg" alt="Metroid Prime 4: Beyond's title screen at 61 fps on an AYN Odin 3" width="880">

*Its title screen, with the performance overlay: 61 fps, 16.5 ms frames, 3.1 GB.*

## Compatibility

[The compatibility page](https://aidencantcode.github.io/SwitchUNative/compat/) lists every game: whether it plays, its version, its frame rate, who added it, and what SwitchUNative
changed. It and [the website](https://aidencantcode.github.io/SwitchUNative/) are made from this repository (`switchu/compat.py`, `switchu/site.py`)
and published by GitHub Pages on every push, so they follow the games added here and in Peanuts Native.

Who added each game, what its profile patches and how far it plays are all written in **[Peanuts Native](https://github.com/igawa6/peanuts-native)**:
each game's notes are in its `dm/games/<title ID>/README.md` there.

## Building

See [SWITCHU.md](SWITCHU.md): how this fork follows Peanuts Native, what it changes, and how to build the APK.

## Credits and license

SwitchUNative is built on Peanuts Native and Banana Native, and keeps their licences: [LICENSE](LICENSE) (MIT) for the code, and
[android/NOTICE.md](android/NOTICE.md) for what the APK includes (with frame generation in, the APK is GPL-3.0-or-later).

Thanks to Peanuts Native's contributors for the engine and every game profile; Nlib and TitleDB, SteamGridDB and TheGamesDB for the store info and art.
The look takes ideas from iiSU and Cocoon, and its glass from DrasticRA. The glass shader is a port of [ybouane/liquidglass](https://github.com/ybouane/liquidglass)
(MIT; its notice is in [switchu/THIRD_PARTY.md](switchu/THIRD_PARTY.md)). SwitchUNative is not affiliated with any of them, nor with Nintendo.
