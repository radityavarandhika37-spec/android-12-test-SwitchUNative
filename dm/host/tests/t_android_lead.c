// The early end of the game's fence wait (dm/gfx/vk_android/vka_lead.h; vka_exec.c DM_VK_SYNC_LEAD): the switch's values, the passes that fit the lead, the mark waited on
#include <stdio.h>
#include "../../gfx/vk_android/vka_lead.h"
static int fails;
#define CHECK(c, what) do { if (!(c)) { fails++; printf("FAIL %s:%d: %s\n", __FILE__, __LINE__, what); } } while (0)
int main(void) {
    CHECK(vka_lead_ms(0) == 0 && vka_lead_ms(-3) == 0, "off");
    CHECK(vka_lead_ms(1) == 4 && vka_lead_ms(2) == 2 && vka_lead_ms(12) == 12 && vka_lead_ms(99) == 12, "on, given and largest");
    // passes end at 0, 5, 10, 12, 13, 14 ms; a tick is 100 ns
    const uint64_t t[6] = {1000, 51000, 101000, 121000, 131000, 141000};
    CHECK(vka_lead_first(t, 6, 100, 4e6) == 2, "4 ms: the mark at 10 ms is the first one inside (its edge counts)");
    CHECK(vka_lead_first(t, 6, 100, 3.9e6) == 3, "3.9 ms: the mark at 12 ms");
    CHECK(vka_lead_first(t, 6, 100, 0.5e6) == 5, "a last pass longer than the lead: only the end");
    CHECK(vka_lead_first(t, 6, 100, 1e9) == 0, "a submission shorter than the lead: its first mark");
    CHECK(vka_lead_first(t, 1, 100, 4e6) == 0 && vka_lead_first(t, 0, 100, 4e6) == 0, "one mark or none");
    const uint64_t back[3] = {500, 900, 100};
    CHECK(vka_lead_first(back, 3, 100, 4e6) == 2, "marks out of order (a counter that wrapped): only the end");
    // the place where the copies start: 12 passes, the last 3 take the lead
    const uint64_t sg[12] = {7, 8, 9, 10, 11, 8, 12, 0, 13, 14, 15, 0};
    CHECK(vka_lead_marker(sg, 12, 3, 1, NULL, 0) == 6, "pass 7 has no draws: the one before");
    CHECK(vka_lead_marker(sg, 12, 3, 3, NULL, 0) == 4, "pass 5's word comes twice: the one before");
    const uint64_t ban[2] = {11, 10}; CHECK(vka_lead_marker(sg, 12, 3, 3, ban, 2) == 2, "words passed over");
    CHECK(vka_lead_marker(sg, 12, 9, 3, NULL, 0) == -2 && vka_lead_marker(sg, 12, 11, 0, NULL, 0) == -2, "the lead takes it whole: from the start");
    CHECK(vka_lead_marker(sg, 12, 0, 3, NULL, 0) == -1 && vka_lead_marker(sg, 0, -1, 3, NULL, 0) == -1, "nothing measured yet");
    const uint64_t eq[6] = {5, 5, 5, 5, 5, 0}; CHECK(vka_lead_marker(eq, 6, 1, 1, NULL, 0) == -1, "no pass told apart");
    CHECK(vka_lead_place_ok(110, 180, 63, 8) && vka_lead_place_ok(239, 309, 63, 8), "the same place in frames of 180 and 309 passes");
    CHECK(!vka_lead_place_ok(-1, 180, 63, 8), "it did not come");
    CHECK(!vka_lead_place_ok(20, 180, 63, 8) && !vka_lead_place_ok(150, 180, 63, 8), "far too early, too late");
    CHECK(vka_lead_mark_of(6, 3, 0) == 2, "three passes before the end");
    CHECK(vka_lead_mark_of(6, 0, 0) == -1 && vka_lead_mark_of(6, -1, 0) == -1, "nothing fits, or nothing measured yet: the fence");
    CHECK(vka_lead_mark_of(6, 3, -1) == -1, "no private copies: the fence");
    CHECK(vka_lead_mark_of(3, 3, 0) == -1 && vka_lead_mark_of(4, 3, 0) == 0, "a submission with fewer marks than the lead took");
    CHECK(vka_lead_mark_of(90, 12, 71) == 77, "the same length again: the tail");
    CHECK(vka_lead_mark_of(80, 12, 71) == 70, "shorter: not before the last pass without copies has ended");
    CHECK(vka_lead_mark_of(72, 12, 71) == 70 && vka_lead_mark_of(71, 12, 71) == -1 && vka_lead_mark_of(60, 12, 71) == -1, "no pass with copies left: the fence");
    for (int n = 1; n < 120; n++) for (int t2 = -1; t2 < 30; t2++) for (int sn = -1; sn < 120; sn += 7) {
        int q = vka_lead_mark_of(n, t2, sn); CHECK(q == -1 || (q < n - 1 && sn >= 0 && q + 1 >= sn && n - 1 - q <= t2), "every pass after the mark has copies, never more than the tail"); }
    if (fails) { printf("t_android_lead: %d failures\n", fails); return 1; }
    printf("t_android_lead: ok\n"); return 0;
}
