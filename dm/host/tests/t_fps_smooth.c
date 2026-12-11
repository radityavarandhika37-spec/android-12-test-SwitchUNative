// SWITCHU: smooth frame pacing (fps_smooth.h): the rates a limit and a panel give, a slow game held one rate down, a try of the rate above that fails and waits twice as
// long, one that holds, and a single long frame left alone
#include "../fps_smooth.h"
#include <assert.h>
#include <stdio.h>

static const uint64_t S = 1000000000ull;
// frames at `rate` fps for `secs` seconds from *t; a frame is late when the game needs longer than the held rate's period (work ns a frame)
static int vsync;   // the game waits for its own vsync: its frame time is the period it is held to, whatever its work
static int run(fps_smooth *s, uint64_t *t, double secs, uint64_t work) {
    int r = s->rate[s->at];
    for (uint64_t end = *t + (uint64_t)(secs * S); *t < end;) {
        uint64_t period = S / (uint64_t)r, step = work > period ? work : period;
        *t += step; r = fps_smooth_frame(s, *t, work > period + 1000000ull, vsync ? step : work);
    }
    return r;
}

int main(void) {
    fps_smooth s; uint64_t t = 1;
    fps_smooth_setup(&s, 120, 120, t);
    assert(s.n == 4 && s.rate[0] == 120 && s.rate[1] == 60 && s.rate[2] == 40 && s.rate[3] == 30);
    fps_smooth_setup(&s, 90, 120, t); assert(s.n == 4 && s.rate[0] == 90 && s.rate[1] == 60);   // a limit the panel does not divide stays the top
    fps_smooth_setup(&s, 60, 60, t); assert(s.n == 2 && s.rate[0] == 60 && s.rate[1] == 30);
    fps_smooth_setup(&s, 0, 120, t); assert(s.n == 0 && fps_smooth_frame(&s, t, 1, 0) == 0);      // no limit: nothing held

    // a game that needs 11.6 ms a frame (86 fps) at a limit of 120 on a 120 Hz panel: 60 after the first second
    fps_smooth_setup(&s, 120, 120, t = 1);
    assert(run(&s, &t, 1.2, 11600000) == 60);
    // it stays 60 while 120 fails: tries after 5, 10, 20 s, each one window long
    int tries = 0; uint64_t until = t + 40 * S;
    while (t < until) { int was = s.at; run(&s, &t, 0.05, 11600000); if (s.at < was) tries++; }
    assert(tries == 3 && s.rate[s.at] == 60 && s.wait_s == 40);

    // the scene gets lighter (6 ms a frame): the next try holds and 120 stays
    t = s.try_at; assert(run(&s, &t, 3.5, 6000000) == 120);
    assert(!s.trying && s.wait_s == 5);

    // one 300 ms stall at 120 (a load): not 8 % of a window's frames, the rate stays
    fps_smooth_setup(&s, 120, 120, t);
    run(&s, &t, 0.5, 6000000); t += 300000000ull; fps_smooth_frame(&s, t, 1, 300000000ull); assert(run(&s, &t, 1.5, 6000000) == 120);

    // a heavy stretch (30 ms a frame): 60, then 40, then 30, a rate a second
    fps_smooth_setup(&s, 120, 120, t);
    assert(run(&s, &t, 1.1, 30000000) == 60 && run(&s, &t, 1.1, 30000000) == 40 && run(&s, &t, 1.1, 30000000) == 30);
    // a loading screen (30 ms a frame) for 60 s holds 30 and backs the tries off; after it the game needs 9 ms: it fits 40 and 60 with room, so they are tried at once;
    // 120 (9 ms does not fit 8.3) only on the timer
    fps_smooth_setup(&s, 120, 120, t);
    assert(run(&s, &t, 60, 30000000) == 30 && s.wait_s >= 40);
    assert(run(&s, &t, 2.2, 9000000) == 40 && run(&s, &t, 2.2, 9000000) == 60);
    // a game that waits for its own vsync shows no room: back up on the timer only
    vsync = 1; fps_smooth_setup(&s, 120, 120, t);
    assert(run(&s, &t, 3.3, 30000000) == 30);
    uint64_t t0 = t; while (s.rate[s.at] == 30) run(&s, &t, 0.1, 9000000);
    assert(t - t0 >= 4 * S);
    vsync = 0;
    // room the rate above does not keep (the frame time fits 120, the frames do not): one try for the room, then only the timer's
    fps_smooth_setup(&s, 120, 120, t);
    assert(run(&s, &t, 1.1, 11600000) == 60);
    int n120 = 0; until = t + 30 * S;
    while (t < until) {   // at 60 the game reports 6 ms frames; at 120 its frames are late
        int was = s.at; uint64_t per = S / (uint64_t)s.rate[s.at];
        t += per; fps_smooth_frame(&s, t, s.rate[s.at] == 120, 6000000);
        if (s.at < was) n120++;
    }
    assert(n120 <= 3);   // the room's try, then the timer's at 5 and 10 s (and 20 s past the 30)
    puts("smooth frame pacing: even rates, held one down when late, tries that fail back off, a try that holds, a single stall left alone, room for the rate above tried at once, a vsync-bound game on the timer");
    return 0;
}
