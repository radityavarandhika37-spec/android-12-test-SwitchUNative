# Another Crab's Treasure (`0100A21017C42000`)

Aggro Crab's soulslike, on Unity 2020.3.48f1 (IL2CPP) for the Switch, SDK 16.2.4, with FMOD. 64-bit; modules `main`, `subsdk0` and `sdk`. A profile of
SwitchUNative's own.

**Status (current): bring-up.** The pack builds from update v655360 (2.0.001.6). On an AYN Odin 3 (Turnip Gen8 V39) the first start prepares 31,059
shaders in about three minutes, then the game reaches its title screen at **121 fps** (8.3 ms frames, 4.4 ms of GPU time) with display pacing at a cap
of 120 (2026-12-11). Play past the title screen is not yet checked.

![The title screen at 121 fps on an Odin 3](../../../switchu/media/crab-title-120fps.jpg)

## Builds

| Version | Module | Build ID |
|---|---|---|
| update v655360 (2.0.001.6) | `main` | `807a2202464d445b25618092ce47802c` |
| update v655360 (2.0.001.6) | `subsdk0` | `091bc184412bfb0ec5e395eafa4f7dd1` |
| update v655360 (2.0.001.6) | `sdk` | `12f161039300861f1054371f0e36b8c9` |

## Shaders

62,349 shader stages in the survey (31,061 pixel, 31,057 vertex, 100 compute, 65 hull, 65 domain, 1 geometry), all read; 31,059 pipelines prepared on
the first start.

## Frame rate

Caps from 60 to 120 with display pacing, as DREDGE (Unity too). Whether the game steps by measured time at 120 is still to be checked in play.
