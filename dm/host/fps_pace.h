// PEANUTS: the host frame limiter's schedule (hle_fpslock.c fps_limit_wait), kept apart so a test can drive it with its own clock.
// *next is the deadline of the coming frame (0 = no schedule yet). The return value is the time to sleep until (0 = do not wait); *next is moved on by one period.
// A deadline further than one period ahead is the lead a longer period left (the cap raised from 30 to 45 or 60, a 30 fps movie over): it is cut to one period. Kept, it
// outran the frames for good: each frame moved it on a whole period, frames came sooner than that, so the wait was never taken again and the cap was lost until a long stall
#ifndef DM_FPS_PACE_H
#define DM_FPS_PACE_H
#include <stdint.h>
static inline uint64_t fps_pace_next(uint64_t *next, uint64_t now, uint64_t period) {
    uint64_t wake = 0;
    if (*next > now + period) *next = now + period;
    if (*next > now) { wake = *next; now = *next; }
    *next = (*next > now || (*next && now - *next < period / 2) ? *next : now) + period;   // keep the phase through small lateness, restart after a long frame
    return wake;
}
// SWITCHU: fast forward's speed from now on (hle_fpslock.c ff_tick): n frames came in dt ns at cur percent, want percent is asked for, a frame may hold step_ms of game time.
// The speed that keeps the frames within it, down at once, up by half at a time; a change under 5 % is not made; 110 to want
static inline int ff_govern(int cur, int want, uint32_t n, uint64_t dt, int step_ms) {
    uint64_t most = dt ? (uint64_t)n * (uint64_t)step_ms * 100000000ull / dt : 0;   // percent: the frames a second times a frame's game time
    int t = most > (uint64_t)want ? want : (int)most;
    if (t < 110) t = 110;
    if (t > want) t = want;
    if (t > cur + cur / 2) t = cur + cur / 2;
    int d = t > cur ? t - cur : cur - t;
    return d * 20 < cur && t != want ? cur : t;
}
#endif
