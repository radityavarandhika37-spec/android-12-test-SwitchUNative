# SwitchUNative changelog

Since v0.1.0, SwitchUNative has its own version numbers, and each release names the Peanuts Native version it is built on:
**SwitchUNative v0.1.1 (Upstream Peanuts 0.1.10)** is [Peanuts Native 0.1.10](https://github.com/igawa6/peanuts-native/releases/tag/v0.1.10-1)
with SwitchUNative's own changes, below. Earlier releases were named after the Peanuts Native version alone (0.1.10, builds 1 to 13).
Everything Peanuts Native changed is in its own release notes.

## v1.0.25

A new game, and liquid glass in the game menus.

### New game
- **My Little Puppy**: a new port (Unity 2022.3). Plays at 60 fps, and at **120 fps** with the 120 cap, on an Odin 3. Save states work in it.

### Game menus
- **Liquid glass**: the game menu and the quick menu are now clear glass over the running game, bent at their edges, with a light blur and a tint
  that keeps the words readable over a bright scene. Before, the glass never received a picture of the game and drew over a dark fill. The frosted
  look is still there: Quick menu, *Menu settings*, *Glass*: **Liquid glass** or **Tinted**. It changes at once.
- **Both menus at once**: with the game menu and the quick menu open side by side, a touch on the quick menu now works straight away. Before, the
  first touch only closed the game menu.

## v1.0.2

Save states for every game, and more fixes for Tears of the Kingdom.

### Save states
- **Save the game at any moment and go back to it**, as in an emulator: Back, then *Save states*. Four places for each game, each with its picture and time, and a bar while it
  saves or loads. Saving takes one to three seconds. A state also loads after the app was closed or the device restarted: start the game, wait for its first screen, then load.
- Tested in Tears of the Kingdom, Dying Light, Kingdom Come: Deliverance, Sniper Elite 4, Sifu, Another Crab's Treasure, DREDGE, Undertale and DELTARUNE. Other games should work too;
  where one cannot be saved, the menu says why.
- A state belongs to the version of the app, the game and its mods it was made with: **after an app update old states no longer load.** Keep using the game's own saves for real progress.
- A state made while a movie plays loads only until the app is closed.

### The Legend of Zelda: Tears of the Kingdom
- **Steady 60 fps** (on by default): up to 60 fps in busy places such as Lookout Landing, about 50 before. The white flashes an earlier test version had are gone.
- **No more pattern in the shading of shrine walls**: *Sharper ambient occlusion* drew a fine weave on flat walls that crawled with the camera.
- **Cheats for version 1.4.3**: the built-in ones were those of 1.0.0 and did nothing. 65 cheats for 1.4.3 are in now, with a new one for 999,999 rupees.

### Every game
- **Fewer stutters while moving**: memory for new textures is made ready in the background, and small memory pools are placed much faster. In Tears of the Kingdom the longest
  frame of a test run went from 43 ms to under 30.

### Sniper Elite 4
- The magenta texture fix from v1.0.1 ran for every game. It is now this game's own option (*Magenta texture fix*, on by default), and other games no longer use it.

## v1.0.1

The first full release since v0.1.1: everything in the 1.0.0 pre-releases below, and a round of fixes for Tears of the Kingdom.

### The Legend of Zelda: Tears of the Kingdom
- **Rain and smoke are back**: falling raindrops, the smoke of defeated enemies and some other effects were invisible.
- **Shrine floors** no longer flicker with dark triangles (*Shrine floor fix*, on by default).
- **Ambient occlusion** is drawn in more detail (*Sharper ambient occlusion*, on by default).

### Every game
- Long sessions keep their frame rate: a log helper's table filled up after a while and slowed down every draw.

### Sniper Elite 4
- Magenta textures in the campaign and the menus, and a broken picture after going back to the main menu, are fixed. Found and fixed by
  [ridhanwara](https://github.com/ridhanwara) (#18), tested on a Galaxy S23.

### Fast forward
- **Up to 16x.** A game whose frames cannot keep up runs as fast as they allow, and the badge shows that speed.
- The game's whole sound could stay gone after fast forward. It now keeps its output open and goes on.
- Known issue: after switching fast forward on and off many times, single sounds (footsteps, music, weapons) can stay missing until the game is started again.
- It no longer switches between docked and handheld, which many games answer with a pause. It lowers the drawing resolution instead (*Lower resolution while fast*, on by default).

### Overlay
- The MangoHud-style overlay shows 1% lows and the other rows the built-in overlay has.

## v1.0.0 pre-release 4

A fix release: Tears of the Kingdom runs at full speed again.

### Fixes
- **The Legend of Zelda: Tears of the Kingdom** dropped to **23-41 fps** in pre-release 1 to 3 (80 fps in Peanuts Native on the same Odin 3). A vertex
  data fix made for Sniper Elite 4 was switched on for every game, and on many of Tears of the Kingdom's draws it read and copied vertex data on the
  CPU. It is now off for every game but Sniper Elite 4: Tears of the Kingdom's draws cost what they cost before, and it holds 60 fps with Smooth
  frame pacing on (turn it off to let it run between 60 and 120).
- **Sniper Elite 4** keeps the fix as a game option, *Foliage fix*, on by default, so its terrain and foliage draw as before.

## v1.0.0 pre-release 3

### New game
- **Another Crab's Treasure** (`0100A21017C42000`, update 2.0.001.6): a new profile. It reaches its title screen at **121 fps** on an Odin 3;
  play past the title is still being checked.

### Cubes, the new Home
- **Cubes is the default theme**: the shader screen's glass cubes and rings of lights, turning slowly behind Home. A soft window in the hero art lets
  them show through it. On pages over Home (Settings, the Store) they step back under a veil, so the words stay easy to read. Glow, Waves and the
  other styles stay in Studio › Themes and Studio › Background. If you were on Glow, the old default, Home moves to Cubes once.
- **Accent from the background**: with your own picture, GIF or video as the background, Studio › Background › *Accent from the background* takes
  its two strongest colours for the buttons, rings and glows. Turn it off and your own accent comes back. Choosing an accent or a theme yourself turns it off.

### Fast forward
- **Settings › Controls › Shortcuts**: the quick menu button, a **fast forward button** of your own and *Hold to fast forward* in one place.
- **Settings › Graphics › Speed › Fast forward speed**: how fast fast forward runs, 3x by default.

### Settings
- Settings show what players change: the resolution, the GPU driver, the frame rate and so on. The 18 rows only a few people need (FSR sharpness, the
  CRT filter, pop-up placement, build and mod kits and others) moved to Developer › Fine-tuning. Search still finds all of them.
- Help text for the Cheats & saves rows.

### Fixes
- **Building games with many shader files** (for example Metroid Prime 4: Beyond on a 24 GB phone) could stop with *MemoryError* near the end. A shader
  that several files hold is now kept in memory once, and a build that still runs out of memory steps down and carries on, up to three times.
- Home's game menu left a dark band at its bottom after sliding in; the glass now redraws when it moves.
- The game page's Advanced tile is glass like the rest.
- Changing a colour in Studio no longer leaves Home sharp behind the page; it stays blurred.

### GitHub
- A new banner at the top of the README: the mark among the glass cubes, in a light and a dark version.

## v1.0.0 pre-release 2

### Preparing shaders
- **A new shader screen**: a cluster of glass cubes in the accent gradient floats and turns in 3D, circled by two tilted rings of lights. The outer ring
  fills as the shaders are done; while the count is unknown, a light runs around it. The game's cover and name sit small below.
- Studio › Background › **Preview the shader screen** shows it without starting a game.

### Fixes
- About: the supported-games carousel was drawn faded after its first tile; it is at full colour again.
- Section headings (for example ON-SCREEN CONTROLS) were hard to read over bright waves; they are lighter now, with a soft shadow.

## v1.0.0 pre-release 1 ("Welcome U to SwitchUNative" preview)

A preview of 1.0.0 to play with while it is finished. Still on Peanuts Native 0.1.10. The full 1.0.0 adds Another Crab's Treasure, the new
website and performance work.

### New look
- **Intro**: glass panels over moving accent waves, the SwitchUNative mark turning to glass, then Home (a tap skips it; Studio turns it off).
- **Glow backdrop** (the new default): moving gradient waves with fireflies. The accent gradient replaces yellow everywhere, the in-game menus included.
- **New icon**: the accent tile with a white U, a small white piece in its middle. It is also the app icon.
- **Welcome screen**: "Welcome to SwitchUNative", the version, and a reminder that SwitchUNative is free and only shared on GitHub.
- **About**: the new mark and a moving carousel of every supported game.
- **In-game menus**: frosted, smoked glass with the game blurred behind it, accent-gradient focus rings.
- **Performance overlay**: a MangoHUD-style layout (GPU, CPU, RAM, battery, FPS, frame-time graph) in the Unispace font; the old styles stay in its settings.
- **Fast forward** badge: an outlined icon with the speed.
- Glass panels are prepared at start, so moving quickly between pages no longer shows them late.

### On-screen controls
- **Layout editor** (in-game panel › Controls › Edit the controls layout):
  - **Groups / Buttons**: move and pinch-resize a whole group, or one control.
  - **All games / This game**: give a game its own layout. It starts as a copy of the shared one.
  - **+ Combo**: a button that presses several buttons at once (for example L+R).
  - **Hide / Show** a control. A combo can be removed.
  - **Opacity**.
- The controls take a light touch of the accent gradient: the rims, and the fill while a control is held.

### Portrait
- Home in portrait has a shorter hero, larger tiles and the button hints above the dock (they used to sit on top of it). Turning the device rebuilds Home for its new shape.

### Games and playback
- **Smooth frame pacing**: a steady frame rate that the screen shows evenly.
- **Sifu**: occlusion and texel-buffer fixes.

### Known issues
- **Sniper Elite 4**: the first mission's textures still draw pink or striped.
- Not tested on a first start: the welcome and setup screens with the new mark.

## v0.1.1 (Upstream Peanuts 0.1.10)

Built-in cheats for the supported games, and Dying Light at 60 fps. Still on Peanuts Native 0.1.10; the merge of Peanuts 0.1.11 comes in a later release.

### Built-in cheats
- **Cheats come with the app** for 102 of the 170 supported games (39 of them for the exact version their profile runs): the gameplay codes of
  [switch-cheats-db](https://github.com/HamletDuFromage/switch-cheats-db) (GBAtemp's collection; all credit to the codes' authors), extracted on the
  first start. Every cheat is off until you turn it on in the in-game **Quick menu › Cheats** (live, with All off) or in Mods & Cheats.
- **Updates:** the app checks the database at most once a day and takes a newer release; Settings › Updates › **Cheats database** checks now.
- A cheat file's master codes (setup code, often a hook in the game's code) now wait until a cheat is on, and go back when the last one is turned off
  (`DM_CHEATS_MASTERS_ALWAYS=1` runs them always, as Atmosphère does).

### New games
- **Dying Light Platinum Edition** (update 1.0.5): a new profile. Plays on an AYN Odin 3 at **60 fps** by default (the game's own rate is 30; caps up to 120,
  64 to 88 fps there). Its movies drew one flat colour: the engine hands the decoder its own frame memory with a capacity of 8 and copies from it afterwards,
  which works on the Switch because the SDK's decoder never checks the capacity. The host now writes the frame there too. 83 shaders get dual-source
  blending (without it the 3D scenes lost their lighting), a friends-list call no longer aborts the boot, and the engine gets its 12 GB address region.

### Known issues
- **Sniper Elite 4**: in the campaign's first mission many textures draw pink or striped (the shooting ranges are right). The game's files, its reads and
  the texture data it uploads are all correct; the fault is in how those textures are drawn, and is being worked on. Also open: no bloom or lens flare
  around the sun, and a single flicker on very fast camera turns.

## v0.1.0 (Upstream Peanuts 0.1.10)

SwitchUNative's first release under its own name. The focus is unchanged: performance, and the newest games running natively.

### New games
- **Sniper Elite 4** (update 1.3 and its 13 add-ons): a new profile. Plays on an AYN Odin 3 at **90 to 110 fps** with a 120 cap, rendered as on the Switch.
  The game records its G-buffer pass setup once into a 1 KB slot sized for the Switch's own command encoding. The host's larger commands overflowed
  that slot into memory the game reuses every frame, so after a few frames the scene was drawn without its G-buffer and the lighting smeared everything.
  The overflow now stays in host memory (`DM_NVN_CMD_OVERFLOW_HOST`, on for this game). Vertex streams with an unaligned stride (its terrain and
  foliage) are repacked for Adreno, which stops the foliage flickering.
- **Kingdom Come: Deliverance Royal Edition**: plays at **66 to 67 fps** on an Odin 3 (cap 90). It needed local sockets to boot offline
  (`DM_SOCK_LOOPBACK`: datagram sockets on 127.0.0.1 inside the app, nothing reaches the network), a reader for CryEngine's shader caches, and its
  45 fps present delay lifted with rows from masagrator's [FPSLocker-Warehouse](https://github.com/masagrator/FPSLocker-Warehouse).
- **Sifu** (from Peanuts PR #1203 by NagaseKouichi): plays; the game's own 45 fps limit is lifted (`DM_UE_UNCAP`): 67 to 73 fps in play, up to 119.
- **DELTARUNE** 1.10 and **Undertale** 1.11 (the OpenGL front from Peanuts PRs #1202, #995 and #1204): both play at their own 30 fps.
  DELTARUNE's chapter select restarts the game with the chapter to load (`nn::oe::RestartProgram`), which the launcher now does.
- **DREDGE** (update 1.5.3 and four add-ons): a new profile. Plays at caps of 60 and 120. Kept at 1x resolution (its dark geometry turns red when scaled).
- **DOOM Eternal** (update 1.15): a profile; a steady 30 fps on an Odin 2, with squares of wrong lighting left. On hold.

### Fixes
- **Disco Elysium**: entering the game after character creation no longer crashes (a 64 GB alias region).
- **Mods**: a code mod turned off in the Mods tab no longer keeps playing from its old build after Restart, and one turned on is used.
- **Home**: "Added to your library" only shows for games that are really new, not for games the scan lists late.

### Under the hood
- The rewriter takes unframed IL2CPP pointer thunks padded with traps (`tail_call_padded`, from Banana Native v0.3.43).
- Removed: the Mods & Cheats › Patches section.

## 0.1.10, build 3

### New games
- **Borderlands 3** (update 1.0.3 and its six add-ons): a new profile. Plays on an AYN Odin 3 at 60 fps (GPU about 11 ms) with sharp textures, the right
  lighting and the landscape drawn; the add-ons' stories are offered. Its Oodle-compressed shaders are decoded on the PC with the open-source ooz decoder.

### Fixes
- **Black lighting in some games**: a cube texture viewed as one cube read as nothing (NVN counts cubes, Vulkan faces); now it reads the whole cube.
- `nn::vi::OpenDisplay` by name no longer crashes.
- **Games made of several programs** (a menu that starts the game as another program): the launcher starts the program the game asks for, with its parameter.

### On hold
- Assassin's Creed The Rebel Collection: Black Flag plays, Rogue draws nothing; set aside for now.

## 0.1.10, build 2

### New games
- **The Elder Scrolls V: Skyrim**: a new profile, and a reader for Bethesda's `.bsa` archives and the `.fxp` shader package (23,133 shaders). Plays on an
  AYN Odin 3: the Bethesda logo, the menu, and the opening cart ride into character creation at a steady 60 fps. Up to **120 fps, experimental**: above 60
  the frame rate cap reads Experimental, with a warning that the game's physics may misbehave. Performance still feels a bit uneven in play; to be looked at.
  What it took: a 50 GB address region for its allocator; GPU timer reports written as the GPU writes them (the logo movie waited on them for good, a
  black screen); and three programs in the game's code the shader split had missed.

### Under the hood
- Frame rate cap: a game's profile can carry its own warning for caps above 60 (`fps_high_note`), shown in Game settings and the in-game panel.
- Thread dumps show where a thread polling with sleeps is in the game's code (it found Skyrim's hang).

## 0.1.10 (first public release)

### New games
- **Assassin's Creed The Rebel Collection** (Black Flag and Rogue): a new profile, and a reader for AnvilNext's `.forge` archives so all 147,601 of its
  shaders split. Up to 120 fps. Not run on a device yet.
- **Metroid Prime 4: Beyond**: a new profile (Retro's engine, as Metroid Prime Remastered), 248,405 shaders. Plays on an AYN Odin 3: the opening
  cinematic at a locked 60 fps, and every effect in play drawn as it should be. A crash now and then 30–40 s into a load (the game's GPU timer
  queries ran out while shaders compiled) is fixed by a 5-instruction patch of the game's code. Capped at 60: the game steps once a frame, so 120 ran it twice as fast.
- **Disco Elysium - The Final Cut**: boots to its menu, up to 120 fps.
- **Little Nightmares III**: boots to its title screen, up to 120 fps.
- **The Wolf Among Us Remastered** and **80's OVERDRIVE**, as before; up to 120 fps for The Wolf Among Us.

### Adding a game
- A **+** on Home's dock opens the installer: pick the game, its update and its DLC (NSP, NSZ, XCI, XCZ or .nup). There is one games folder, and each
  game is built into a folder named after it.
- **Version check**: the installer shows the version of your files beside the version the game was tested with (for example `1.0.3 · v196608`
  against `1.0.1 · v65536`), in red on a mismatch: VERSION MISMATCH (a newer or older update), UPDATE NEEDED, or REGION MISMATCH (another
  release's title ID). **Build anyway** builds an untested version after a warning that the game may not start or may crash.
- **Progress on Home**: a rainbow ring fills round the game's tile as it builds; its art is black and white until it is installed and takes its colour
  as the build goes on. When it is done, the rainbow runs round the screen's edge with a chime and a notification.

### The look
- **Glass**: every panel is a slab of glass that bends what is behind it, with coloured fringes at its edges and a Fresnel rim (a port of
  ybouane/liquidglass's shader). Studio › Glass: **Glass**, **Tint** (a light frosted colour, cheaper) or **Solid colour**, and sliders for
  **Roughness** (clear to matte), **Refraction**, **Edge light** (the rim's white line) and **Rainbow edges** (red and blue split at the rim, as
  a lens does).
- **Home**: the user chip, the clock, the dock and the games' pane are all glass, and the glass bends the hero art. Tap **SwitchU** for the version,
  with the rainbow and a chime.
- **Selection highlight** (Studio › Colours): a ring of glass in the accent, a turning gradient (the default), the rainbow or your own colour;
  thin to extra thick; glow off, soft or strong; or a plain line. One highlight follows the controller everywhere, Peanuts' own pages included.
- The colour wheel works with a controller (left and right: hue; up and down: colour; L and R: brightness).
- Peanuts Native's Settings, a game's settings and Builds in SwitchUNative's glass and colours (Studio › Games and saves, on by default).

### Speed
- The Store and every page over Home run at the display's rate: Home under a page is one soft still picture instead of a live blur (on an Odin 3
  the Store went from 16 to 30 fps to 120 fps), and glass that is scrolled away or covered is not drawn again.
- Store info and pictures are kept in **SwitchUNative/Data** (game info, your art picks) and **SwitchUNative/Cache** (downloaded pictures and
  ready-made thumbnails), so the Store opens without the network and without decoding big pictures again. Studio › Art sources shows the cache's
  size and clears it. Art that arrives later replaces only the pictures it concerns; the page is no longer made again.

### Games and saves
- Saves live in `SwitchUNative/Saves/<game name>`, and games in `SwitchUNative/Games/<game name>`; Settings moves them and keeps a record of
  every move, so a future version can do the same.

### Store and art
- A store page for every game: description, screenshots, hero art and logo (Nlib/TitleDB by title ID; SteamGridDB and TheGamesDB with your own
  free API keys, entered in Studio › Art sources). Change any game's icon, hero or logo, or import your own.

### Fixes
- Fast moves along the shelf no longer leave the hero art blank.
- The dock's highlight is no longer cut off; the app is full screen.
