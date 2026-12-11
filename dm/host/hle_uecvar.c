// Unreal console variables found by their registered names, and the texture streaming pool the profile's ue_texture_pool raises.
// The rewriter finds each TAutoConsoleVariable the host may write in main (dm/tools/ue_cvar.py: its static constructor's registration, in any Unreal 4 / 5 build) and names it in main's
// fixups (UE_CVAR:<name>); the object holds at +0x10 the pointer to the variable's value, the game thread's copy, then the render thread's. Called on every present (hle_nvn.c)
#include "hle.h"

static int rd(uint64_t a, void *out, size_t n) { return a >= 0x1000 && !plat_mem_read(a, out, n); }

// main's offset of the TAutoConsoleVariable registered under `name`, 0 if the rewriter found none (not an Unreal main, not one of ue_cvar.py's NAMES, or registered at two objects)
uint64_t dm_ue_cvar(const char *name) {
    for (int i = 0; i < g_nmod; i++) if (!strcmp(g_mod[i].name, "main"))
        for (int k = 0; k < g_mod[i].n_ue_cvar; k++) if (!strcmp(g_mod[i].ue_cvar[k].name, name)) return g_mod[i].ue_cvar[k].off;
    return 0;
}

// ue_texture_pool: r.Streaming.PoolSize, the megabytes Unreal's texture streamer keeps resident; past it the streamer drops the top mips of the textures in view. The game's
// device profile sets it (DRAGON QUEST VII Reimagined: 200 on the Switch, 1000 on Windows) and the streaming manager reads it again whenever it changes. The host raises a smaller
// value the game sets to the target, whenever the game sets it back; a larger one, or -1 (no pool size: the engine sizes its pool otherwise), stays. The profile key applies on the
// Mac; on iOS only DM_UE_TEXTURE_POOL turns it on (Documents/env.txt), until an iPhone run shows the memory fits. DM_UE_TEXTURE_POOL=0 leaves the game's value
// SWITCHU: variables the rewriter does not look for (not in ue_cvar.py NAMES, so packs made before stay current), found the same way by hand for one main build: each row is
// only used when main's build ID is that build (ue_cvar.py's search on the pack's main.patched.bin, checked on t.MaxFPS against the rewriter's own offset)
static const struct { const char *build, *name; uint64_t off; } k_ue_known[] = {
    { "4a5d86da05a4e7bb7551ab8de5510177", "r.NumBufferedOcclusionQueries", 0x90054c0 },   // Sifu v393216 (t.MaxFPS 0x97bd5e8, as the rewriter found)
};
static uint64_t ue_cvar_any(const char *name) {
    uint64_t o = dm_ue_cvar(name); if (o) return o;
    for (int i = 0; i < g_nmod; i++) if (!strcmp(g_mod[i].name, "main"))
        for (size_t k = 0; k < sizeof k_ue_known / sizeof *k_ue_known; k++)
            if (!strcmp(k_ue_known[k].name, name) && !strcmp(k_ue_known[k].build, g_mod[i].build_id)) return k_ue_known[k].off;
    return 0;
}

// SWITCHU: DM_UE_OCC_LAG=n (live; Sifu's profile option, on by default, sets 1): r.NumBufferedOcclusionQueries, the frames Unreal keeps occlusion queries in flight before its
// render thread reads their results, raised to 1 + n (at most 4; a larger value of the game's stays). At 1 the render thread reads the last frame's and waits for that frame's GPU work, which the replay ends some 14 ms after the frame's recording
// starts (Sifu, Odin 3 at its performance mode's 1.8 GHz): the game, render and RHI threads ran one after another (22 + 32 + 35 % of a core at 81 fps). At 2 they overlap: Sifu's
// courtyard 81 -> 93 fps, frames over 16.7 ms 35 -> 13 of 300 (3 no better; 2026-12-10). Objects coming into view may show one frame later. 0 or unset puts back the game's value
static void ue_occ_tick(void) {
    static int state = -1; static uint64_t obj_off; static int32_t orig[2]; static uint8_t mine[2]; static int nlog;
    if (!state) return;
    const char *e = getenv("DM_UE_OCC_LAG"); int lag = e ? atoi(e) : 0, want = lag > 0 ? 1 + (lag > 3 ? 3 : lag) : 0;
    if (state < 0) {
        if (!want) return;   // looked up the first time it is asked for
        obj_off = ue_cvar_any("r.NumBufferedOcclusionQueries"); state = obj_off != 0;
        if (!obj_off) { LOG("[RED] main: DM_UE_OCC_LAG: Unreal r.NumBufferedOcclusionQueries not known for this main (no rewriter fixup, no row for its build ID): not applied"); return; }
        LOG("main: Unreal r.NumBufferedOcclusionQueries at main+%#llx (DM_UE_OCC_LAG)", (unsigned long long)obj_off);
    }
    if (!want && !mine[0] && !mine[1]) return;
    uint8_t *base = NULL;
    for (int i = 0; i < g_nmod; i++) if (!strcmp(g_mod[i].name, "main")) base = g_mod[i].base;
    uint64_t val;
    if (!base || !rd((uint64_t)(uintptr_t)(base + obj_off + 0x10), &val, sizeof val) || !val) return;   // not created yet
    for (int c = 0; c < 2; c++) {
        int32_t cur, *p = (int32_t *)(uintptr_t)(val + 4 * (uint64_t)c), to;
        if (!rd((uint64_t)(uintptr_t)p, &cur, sizeof cur)) continue;
        if (want) { if (cur == want || (!mine[c] && cur > want)) continue; if (!mine[c]) { orig[c] = cur; mine[c] = 1; } to = want; }
        else { mine[c] = 0; if (cur == orig[c]) continue; to = orig[c]; }
        dm_guest_write_prepare(p, sizeof *p); __atomic_store_n(p, to, __ATOMIC_RELAXED);
        if (nlog < 8) { nlog++; LOG("main: Unreal r.NumBufferedOcclusionQueries (%s thread) %d → %d (DM_UE_OCC_LAG%s)", c ? "render" : "game", cur, to, want ? "" : " off: the game's own"); }
    }
}

void dm_ue_cvar_tick(void) {
    ue_occ_tick();   // SWITCHU
    static int state = -1, target, nlog; static uint64_t obj_off; static const char *src;
    if (!state) return;
    if (state < 0) {
        state = 0;
        const char *e = getenv("DM_UE_TEXTURE_POOL");
        target = e ? atoi(e) : PLAT_IOS ? 0 : DM_GAME_UE_TEXTURE_POOL; src = e ? "DM_UE_TEXTURE_POOL" : "game profile ue_texture_pool";
        if (target <= 0) { if (DM_GAME_UE_TEXTURE_POOL) LOG("main: Unreal r.Streaming.PoolSize left as the game sets it (%s)", e ? src : "iOS without DM_UE_TEXTURE_POOL"); return; }
        obj_off = dm_ue_cvar("r.Streaming.PoolSize");
        if (!obj_off) { LOG("[RED] main: Unreal r.Streaming.PoolSize not found in main by the rewriter (ue_cvar.py; %s %d MB not applied)", src, target); return; }
        LOG("main: Unreal r.Streaming.PoolSize at main+%#llx, raised to %d MB (%s)", (unsigned long long)obj_off, target, src);
        state = 1;
    }
    uint8_t *base = NULL;
    for (int i = 0; i < g_nmod; i++) if (!strcmp(g_mod[i].name, "main")) base = g_mod[i].base;
    uint64_t val;
    if (!base || !rd((uint64_t)(uintptr_t)(base + obj_off + 0x10), &val, sizeof val) || !val) return;   // not created yet
    for (int c = 0; c < 2; c++) {
        int32_t cur, *p = (int32_t *)(uintptr_t)(val + 4 * (uint64_t)c);
        if (!rd((uint64_t)(uintptr_t)p, &cur, sizeof cur) || cur <= 0 || cur >= target) continue;
        dm_guest_write_prepare(p, sizeof *p); __atomic_store_n(p, target, __ATOMIC_RELAXED);
        if (nlog < 8) { nlog++; LOG("main: Unreal r.Streaming.PoolSize (%s thread) %d → %d MB (%s)", c ? "render" : "game", cur, target, src); }
    }
}
