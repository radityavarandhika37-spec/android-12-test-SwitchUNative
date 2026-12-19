// DM_VK_SYNC_LEAD (vka_exec.c): how early the game's wait for a submission may end, counted in the submission's last render passes. Every pass end writes a GPU timestamp and the
// submission's end writes the last one; the marks of a finished submission say how many of its last passes take the lead together. Tested by dm/host/tests/t_android_lead.c
#pragma once
#include <stdint.h>
static inline int vka_lead_ms(int v) { return v <= 0 ? 0 : v == 1 ? 4 : v > 12 ? 12 : v; }   // the switch's value: 1 = on, 4 ms; 2 to 12 = that many ms
// t[0..n-1]: a finished submission's marks in order. The first mark that lies within lead_ns of the last one
static inline int vka_lead_first(const uint64_t *t, int n, double ns_per_tick, double lead_ns) {
    if (n < 2) return n ? n - 1 : 0;
    int m = n - 1;
    while (m > 0 && t[n - 1] >= t[m - 1] && (double)(t[n - 1] - t[m - 1]) * ns_per_tick <= lead_ns) m--;
    return m;
}
// Where the private copies start. A frame's pass count jumps (Tears of the Kingdom: 180, every tenth frame 309 with a shadow map drawn again), so the place is known by what is
// drawn there, not by its number: sig[i] is a word for the first draw of pass i (its shaders; 0: none). Of a finished submission of n marks whose last `tail` passes took the
// lead: the last pass at least `more` before those whose word comes once in it and is not in ban[]. -1: none. -2: the lead takes it nearly whole: copies from its start
static inline int vka_lead_marker(const uint64_t *sig, int n, int tail, int more, const uint64_t *ban, int nban) {
    if (tail <= 0 || n < 2) return -1;
    int cut = n - 1 - tail - more; if (cut <= 0) return -2;
    for (int i = cut; i >= 0; i--) {
        if (!sig[i]) continue;
        int bad = 0; for (int j = 0; j < nban && !bad; j++) bad = ban[j] == sig[i];
        for (int j = 0; j < n - 1 && !bad; j++) bad = j != i && sig[j] == sig[i];
        if (!bad) return i;
    }
    return -1;
}
// A finished submission whose first pass with copies was snap (-1: the place did not come): is the place still good? Not far before what the lead needs, and not well inside it
static inline int vka_lead_place_ok(int snap, int n, int tail, int more) { int at = n - 1 - tail; return snap >= 0 && snap <= at + 12 && snap >= at - more - 40; }
// The mark a submission of n marks is waited on, tail marks before its end (-1: none, wait for its fence). snap: its first pass that has private copies from its first draw
// on (-1: none): every pass after the mark must be one of those, so a submission that came out shorter than the one before is waited on longer
static inline int vka_lead_mark_of(int n, int tail, int snap) {
    if (tail <= 0 || snap < 0) return -1;
    int q = n - 1 - tail; if (q < snap - 1) q = snap - 1;
    return q >= 0 && q < n - 1 ? q : -1;
}
