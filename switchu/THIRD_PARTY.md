# Third-party code in SwitchUNative's own files

Beyond what Peanuts Native and Banana Native include (see [../android/NOTICE.md](../android/NOTICE.md)):

## liquidglass

`android/app/src/main/java/dev/switchu/Glass.java` (the `AGSL` shader) is a port to Android's AGSL of the glass fragment shader of
[liquidglass](https://github.com/ybouane/liquidglass) (`src/shaders.ts`, `FS_GLASS`), by ybouane, published under the MIT licence:

> Permission is hereby granted, free of charge, to any person obtaining a copy of this software and associated documentation files (the "Software"),
> to deal in the Software without restriction, including without limitation the rights to use, copy, modify, merge, publish, distribute, sublicense,
> and/or sell copies of the Software, and to permit persons to whom the Software is furnished to do so, subject to the following conditions:
>
> The above copyright notice and this permission notice shall be included in all copies or substantial portions of the Software.
>
> THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
> FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
> LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS
> IN THE SOFTWARE.

Copyright (c) ybouane (https://github.com/ybouane).

## switch-cheats-db (built-in cheats)

The APK's built-in cheats (`android/app/src/main/assets/cheats_db.zip`, made at build time by `switchu/cheats_db.py`; updated in the app by
`CheatsDb.java`) are the gameplay codes of [HamletDuFromage/switch-cheats-db](https://github.com/HamletDuFromage/switch-cheats-db), a daily
mirror of [GBAtemp's cheat collection](https://gbatemp.net/download/cheat-codes-sxos-and-ams-main-cheat-file-updated.36311/), kept to the games
SwitchUNative supports. All credit goes to the authors of the cheat codes, named in each file. The database publishes no licence; its codes
are not stored in this repository.

For Tears of the Kingdom 1.4.3, which that database lacks, the build also fetches the codes of
[Arch9SK7/MyNXCheats](https://github.com/Arch9SK7/MyNXCheats) (one file at a fixed commit, its resolution codes left out). The credit goes to the
authors named in the file; it publishes no licence either and is not stored here. The files in `switchu/cheats/` are SwitchUNative's own.

## LZ4 (save states)

`dm/third_party/lz4/` is [LZ4](https://github.com/lz4/lz4) 1.9.4 by Yann Collet, under the BSD 2-Clause licence in that folder. It packs save states.

## Unispace (the MangoHUD-style overlay's font)

`android/app/src/main/assets/fonts/unispace_rg.otf` and `unispace_bd.otf` are Unispace Regular and Bold by Ray Larabie
([Typodermic Fonts](https://typodermicfonts.com)), released in 2024 under the
[Creative Commons Zero 1.0](https://creativecommons.org/publicdomain/zero/1.0/) public domain dedication, as the fonts' own licence fields say:
"This font has been released under a no rights reserved Creative Commons Zero license."
