// SWITCHU: Smooth frame pacing (hle_fpslock.c, DM_FPS_SMOOTH): the frame limit held at the highest rate the game keeps up with that the panel shows evenly, so frames do not
// alternate between one and two refreshes. On a 120 Hz panel a game at 86 fps showed 180 frames for one refresh and 118 for two in 300 (Sifu, an Odin 3, 2026-12-10): it
// looks rougher than a steady 60. The rates are the player's limit, then the panel's highest rate divided by 2, 3, 4... down to 30 (120 Hz: 60, 40, 30). Each second of
// frames is a window: 8 % of its frames late for their deadline steps one rate down. A rate above is tried again after 5 s, then after twice the last wait each time the
// try fails (at most 120 s): a game that waits for its own vsync has frames as long as the rate it is held to, so its frame time cannot tell whether it would keep up.
// A failed try costs one window at the higher rate. A window whose frames nearly all (95 %) took less than 90 % of the rate above's period (the game waited in the limiter)
// tries it at once, whatever the wait: after a loading screen held it at 30, a game that can run 60 again goes back within seconds. Such a try that fails is not made again
// until a try holds or the rate goes down on its own: an Unreal game's thread can leave the limiter's period with room while the frames behind it cannot keep the rate above
// (Sifu at 60: a try of 120 every two seconds, each a second of uneven frames). Kept apart so a test can drive it with its own clock
#ifndef DM_FPS_SMOOTH_H
#define DM_FPS_SMOOTH_H
#include <stdint.h>
enum { FPS_SMOOTH_NR = 8 };
typedef struct {
    int top, hz;                       // the player's limit and the panel's highest rate the rates were made for (0: not made yet)
    int rate[FPS_SMOOTH_NR], n, at;    // the rates, highest first (rate[0] = top); at: the one held
    uint64_t win_t0; uint32_t frames, late, fast;   // the window: when it started, its frames, those late for their deadline, those that would fit the rate above
    uint64_t try_at; uint32_t wait_s;  // when to try the rate above; the wait before the next try after a failed one
    int trying, room_try, room_failed; // the window is a try of rate[at]; that try was made for room; such a try failed (no more of them until one holds or the rate drops)
    int changed;                       // the last frame changed the rate (for the log): 1 down, 2 a try up, 3 a try kept
} fps_smooth;

static inline void fps_smooth_setup(fps_smooth *s, int top, int hz, uint64_t now) {
    s->top = top; s->hz = hz; s->n = 0; s->at = 0; s->win_t0 = now; s->frames = s->late = s->fast = 0; s->try_at = 0; s->wait_s = 5; s->trying = s->room_try = s->room_failed = 0; s->changed = 0;
    if (top <= 0) return;
    s->rate[s->n++] = top;
    for (int k = 1; hz > 0 && s->n < FPS_SMOOTH_NR; k++) {
        int r = hz / k;
        if (r < 30) break;
        if (r * k == hz && r < top) s->rate[s->n++] = r;
    }
}

// The period of the rate above the one held (0: at the top)
static inline uint64_t fps_smooth_up_period(const fps_smooth *s) { return s->n > 0 && s->at > 0 ? 1000000000ull / (uint64_t)s->rate[s->at - 1] : 0; }
// One frame of the held rate: late or not, and the game's own time for it (ns from the limiter's last release; 0: not known); returns the rate to hold from now on
static inline int fps_smooth_frame(fps_smooth *s, uint64_t now, int late, uint64_t work) {
    s->changed = 0;
    if (s->n <= 0) return 0;
    uint64_t up = fps_smooth_up_period(s);
    s->frames++; s->late += late != 0; s->fast += up && work && work * 10 < up * 9;
    if (now - s->win_t0 < 1000000000ull) return s->rate[s->at];
    int bad = s->frames >= 10 && s->late * 100 >= s->frames * 8;
    if (bad && s->at + 1 < s->n) {
        if (s->trying) { s->wait_s = s->wait_s * 2 > 120 ? 120 : s->wait_s * 2; s->room_failed |= s->room_try; } else { s->wait_s = 5; s->room_failed = 0; }
        s->at++; s->trying = 0; s->try_at = now + (uint64_t)s->wait_s * 1000000000ull; s->changed = 1;
    } else if (!bad) {
        if (s->trying) { s->trying = 0; s->wait_s = 5; s->room_failed = 0; s->try_at = now + 5000000000ull; s->changed = 3; }
        else if (s->at > 0) {
            int room = !s->room_failed && s->fast * 100 >= s->frames * 95;
            if (now >= s->try_at || room) { s->at--; s->trying = 1; s->room_try = now < s->try_at; s->changed = 2; }
        }
    }
    s->win_t0 = now; s->frames = s->late = s->fast = 0;
    return s->rate[s->at];
}
#endif
