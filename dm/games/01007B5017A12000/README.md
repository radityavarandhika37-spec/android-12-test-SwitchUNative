<!-- PEANUTS: Sifu title profile. -->
# Sifu

Experimental profile for the Switch build with SDK 13.3.2 and main build ID
`4a5d86da05a4e7bb7551ab8de5510177` (display version 0.1). `v393216` identifies the
matched build and shader package in this profile. This is the updated executable, not the base build. The update version is
393216; the optional Deluxe Cosmetic Pack is add-on `01007B5017A13001`
(index 1). Use the original base, update and optional DLC together in the
Peanuts importer. The APK does not include them. Other builds are not verified.

The Unreal alias region leaves 128 MiB for the initial heap after the other
reservations. The Android port's legacy runtime, shader binaries, Vulkan
workarounds and optional FPS changes are not imported into Banana Native.

The Peanuts splitter regenerated 28,368 shader keys (697 compute, 71 geometry,
21,762 pixel and 5,838 vertex) from the matching original input and locally
decoded Unreal archives. This was a targeted scan checked against the previous
profile tables, not a completed full RomFS scan. Keep archives and binary
outputs outside the repository. See [the new-game guide](../../../peanuts/docs/NEW-GAME.md)
for private pack and test app preparation.

## Android validation

On a KONKR Pocket FIT Elite, the tester built the game pack on-device in the
Peanuts test app and confirmed that Sifu `v393216` (display version `0.1`) runs.
In-game DLC access and a system-driver versus Turnip comparison were not
verified. The profile remains experimental and is not in the release list.

## SwitchUNative <!-- SWITCHU -->

The profile is Peanuts Native PR #1203's (NagaseKouichi), taken as it is so the port is not done twice; SwitchUNative's own split regenerated the same tables (28,368 shaders), and SwitchUNative added the rows below. In SwitchUNative's game list (`peanuts/release-titles.txt`).

On an AYN Odin 3 (Adreno 830), Turnip Gen8 V39-patched, update v393216 (2026-12-08):

- **Boot to gameplay:** title, menu, New Game, the prologue's courtyard, with controls working.
- **First start on a phone:** the character, the doorway and other lit surfaces draw black until their pipelines are made. The first run skipped 436,154 draws waiting for background pipelines (`draws skipped waiting` in the `[nvn] pipelines` line); Turnip makes one at a time (`DM_VK_PSO_SLOTS`). Later runs skip almost none and draw the scene as the phone's own driver does: the door measured 42.8 against 42.8 (mean grey level, the same frame of the courtyard).
- **Frame rate:** the game's own Unreal limit (`t.MaxFPS`, `rhi.SyncInterval`) held it at 60 even at a 120 cap, and cost frames below 60. In the same gameplay view it ran 45 fps; with `t.MaxFPS` 120 and `rhi.SyncInterval` 0 (written live: `cvarf` / `cvari` on `ctl.txt`) it ran 67-73 fps, and a close view 119. The host's `fps_target` holds 60 at most, so the `DM_UE_UNCAP` option (`hle_fpslock.c` `ue_uncap_tick`, on by default through the `recommend` row) lifts the game's limit and the player's frame rate cap paces it. Unreal steps by elapsed time, so the game's speed does not change.
- **What limits it in wide views:** the replay's recording (8-9 ms a frame) and the GPU (about 9 ms) run back to back, 16-18 ms from recording start to GPU end. This Odin's performance mode capped the CPU at 1.79 GHz (cores 0-5, of 3.53) and 1.96 GHz (cores 6-7, of 4.32) in every run, here and on the earlier Odin 3, so the recording ran at about half speed. The Odin's own Performance or Max mode (quick settings) lifts it.
- No thread was near a whole core at the game's own limit (`top -H`: replay 26 %, encoder 25 %, GameThread 18 %, RenderThread 16 %).

2026-12-10, the courtyard (2,700 draws a frame), Odin 3 still at its performance mode's 1.8 GHz:

- **Occlusion queries held the threads in a line:** the game, render and RHI threads used 22, 32 and 35 % of a core at 81 fps, and a frame over 16.7 ms was the game thread waiting ~20 ms for the render thread. The render thread read the last frame's occlusion queries (`r.NumBufferedOcclusionQueries` 1) and so waited for that frame's GPU work, which ends some 14 ms after its recording starts. At 2 (written live with `cvari`, then the `DM_UE_OCC_LAG` option, on by default) the threads overlap: **81 -> 93 fps**, frames over 16.7 ms 35 -> 13 of 300; 3 was no better. The variable is not in the rewriter's list (that would make every pack stale), so `hle_uecvar.c` knows its offset for this main build (`0x90054c0`, from `ue_cvar.py` run on the pack's `main.patched.bin`; its `t.MaxFPS` matched the rewriter's).
- **Texel buffers:** `tbuf_copy off` (as Hogwarts Legacy): 933 copies a frame (16.8 MB) were made for read-only texel buffers; viewed in place the recording went 8.4 -> 6.8 ms a frame, with the same picture in the courtyard and at the dojo door.
- **Not it:** the GPU (every profiled frame 8.6-9.8 ms; the 15 ms `GPU busy` frames are queued behind the one before), occlusion queries off (`DM_VK_OCCLUSION=0`, no change), `r.OneFrameThreadLag` 1, the replay thread on the fast cores (`DM_VK_AFF_REPLAY=192`, +1.5 %: both clusters run at about the same clock in this mode).
- A close view (the dojo door, 1,130 draws) runs 119 fps at the 120 cap. The Odin's Performance or Max mode (quick settings) lifts the CPU to 3.5 / 4.3 GHz, which these numbers do not have.
