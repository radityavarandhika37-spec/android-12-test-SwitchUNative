# Save states

[SWITCHU] The whole game as it stands, written to a file and put back: in the same run, or after the app (or the phone) was closed. Android only. Four slots a game in the in-game menu (Back, *Save states*); `DM_CTL` lines `statesave [file]` and `stateload [file]` do the same for tests.

A native port has no emulated console to copy. The game is compiled ARM code running on the phone's own threads, and a good part of what it uses is the host's: threads, events, Vulkan images, sound outputs, files. A state therefore holds the game's memory as it is, and every host object the memory refers to as a description from which it is made again.

## What a state holds

| Part | Where | How it comes back |
|---|---|---|
| Guest memory: heap, mappings, module data, stacks, an Unreal game's heap, the blocks and command memory the host lends | `hle_savestate.c` | Blocks of 256 KiB, LZ4; a load writes only the pages that differ, through `dm_guest_write_prepare`, so a texture over unchanged pages stays as it is |
| The memory map | `hle_svc.c` `dm_ss_map_*` | Mappings undone and made until they match |
| Threads, waits, events | `hle_thread.c` `dm_ss_threads_*` | Registers and TLS; a thread that stood in a host call starts that call again |
| Host variables | `DM_SS_KEEP(v)` beside each | Copied |
| Open files | `hle_fs.c` | Opened again at the same offset; save data itself is **not** part of a state |
| NVN objects' host side: pools, descriptor pools, samplers, program keys, queue bindings | `hle_nvn.c` `nvn_ss_*` | Made again |
| Images the GPU has written | `vka_tex.c` `ss_imgs_*` | Their texels are in the state; every other image is read again from guest memory at its next use |
| OpenGL ES objects of a game that uses OpenGL | `vka_glss.h` | All made again on the game's own OpenGL thread, programs through program binaries |
| Sound outputs and the audio renderer | `hle_audio.c`, `hle_audren.c` | Opened again with the blocks they still had to play |

Everything the memory can point to lies at the same address in every run, so pointers need no translation: `libnxhost.so` itself (`nxplace.c`), the modules, the heaps, the thread blocks, the lent blocks. That is also why a state belongs to **one build of the app**: the memory holds addresses inside the host library. The header carries a hash of the library's code and the module list, and a state of another build, game version or mod set is refused before anything changes.

## The order of a load

1. Header, parts and (for a state of another run) every block are read and checked. A damaged file is refused here.
2. The host's own sound and movie threads leave, every game thread is stopped at a place it can be put back to, the GPU finishes.
3. The last checks that need the game to stand: objects only this run has.
4. From here on the state is put back whole. A failure now ends the app with a message; nothing sensible could go on.

`dm_ss_bound(p, what)` marks a host object that cannot be described (a movie decoder, an Opus decoder manager, an SDK 21 output stream). A state saved while one is open loads only in the run it was made in, and its header says why. `dm_ss_bind_drop` adds how to close one, so a load can close those of this run that the state does not know.

## Adding something

- A new `static` in an `hle_*.c` file that changes while the game runs: `DM_SS_KEEP(name)` (up to 96).
- Something to do before a save or after a load: `DM_SS_BEFORE(f)`, `DM_SS_AFTER(f)`; `f(foreign)` is told whether the state is of another run.
- Something that only works on one of the game's threads: `dm_ss_call(thread, fn, arg)`.
- Any change to what is written: raise `VER` in `hle_savestate.c`.

## Findings

### Objects missing or flickering after a restart
- **Symptom:** after a load in a new run, furniture, walls or a doorway are missing or come and go; a second load is right.
- **Cause:** the stand-in images for unbound bindings (`vka_draw.c` `placeholder`) go through `vka_tex_get` like a game's textures. A load dropped every image the state did not know, the stand-ins among them, while `placeholder` kept its pointers; the freed memory then held an image of the game, which the shaders read instead of zeros.
- **Fix:** `ss_host()`: a texture with no guest storage and no pool is the host's own, never dropped and never saved.
- **Found on:** [Dying Light](../../dm/games/01008C8012920000/README.md).

### "the game's graphics were using memory only this run has"
- **Cause:** command memory the host lends to a command buffer came from `malloc`.
- **Fix:** `hle_nvn.c` `cmdwin_*`: a window at a fixed address, saved with the memory.
- **Found on:** [Sniper Elite 4](../../dm/games/010007B010FCC000/README.md).

### A state cannot be loaded while the intro movie plays
- **Cause:** the movie's decoders were open, and the state had none.
- **Fix:** they are closed by the load (`dm_ss_bind_drop`).

### A slow first minute after a restart
- Not a fault of the state: the images the state does not carry are uploaded again at their first use.

## Limits

- Tied to the exact build of the app, the game's version and its mods.
- Saved during a movie: loads only until the app is closed.
- Not covered: more than one OpenGL context, OpenGL and NVN sharing an image, depth, integer and multisampled OpenGL textures. The save says so and writes nothing.
- The game's save data is not part of a state. A game that checks its save against memory may notice that the save is newer.
- Online play makes no sense with them.

## Check

`statesave`, walk, `stateload`: the same place. Then close the app, start the game and `stateload` on its first screen. Then the same after the phone was restarted: Android's own libraries lie elsewhere then. `DM_SS_CHECK=1` hashes every image at each save and names those that differ from the save before. `t_ueheap` tests the Unreal heap's bookkeeping. Checked this way on the games listed in the changelog.
