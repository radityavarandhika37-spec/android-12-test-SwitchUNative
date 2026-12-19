// Host-initiated guest threads (host background work that calls the game's own allocator / locks, such as the movie player's, needs a complete SDK thread context).
// Approach: on a guest thread (e.g. before guest_main enters nnMain) call the SDK's nn::os::CreateThread / StartThread directly, with a host function as the entry --
// the thread is created by the SDK, so ThreadType, thread handle and TLS slots are all in place, and the game's malloc / nn::os locks work as usual (the lock tag word holds this thread's guest handle).
// Constraints: must be called on a guest thread (SDK thread creation goes through the SVC gate); not exposed to the game.
// Self-test DM_GUEST_SPAWN_TEST=1: before guest_main enters nnMain, start one thread that does "SDK malloc/free + lock an nn::os mutex and check that the owner is itself", and report the result after WaitThread finishes.
#include "hle.h"
#include <stdatomic.h>
#include <unistd.h>
typedef int (*create_fn)(void *tt, void (*fn)(void *), void *arg, void *stack, size_t size, int prio);
typedef void (*tt_fn)(void *tt);
static void *need(const char *n) { void *p = guest_sym(n); if (!p) die("host guest thread: missing symbol %s", n); return p; }
// an entry shim: first register the thread as host-created (hle_thread.c dm_yield_to_core_peers does not wait for them), then run fn
// SWITCHU: the record is in memory a save state carries (dm_lend, where there is room), and the shim notes the registers it was entered with (entry.S): the same thread can be started
// again in another run of the host from right there (dm_guest_thread_resume), with the SDK's frames above it as they were
typedef struct { void (*fn)(void *); void *arg; uint64_t regs[24]; int lent, again; } spawn_arg;
typedef struct { _Alignas(16) uint8_t tt[0x200]; void *stack_alloc; spawn_arg sa; } host_thread;
void dm_thread_mark_host(void); __attribute__((weak)) void dm_thread_mark_again(void *tt);   // hle_thread.c
__attribute__((weak)) void *dm_lend(size_t n); __attribute__((weak)) int dm_lend_free(void *p);   // hle_savestate.c (a test links this file alone)
#if PLAT_ANDROID
void dm_spawn_tramp(void *p); void dm_spawn_resume(void *p);   // entry.S: both go on in dm_spawn_body, which returns to the SDK
#else
static void dm_spawn_tramp(void *p) { void dm_spawn_body(spawn_arg *); dm_spawn_body(p); }
static void dm_spawn_resume(void *p) { (void)p; die("host guest thread: cannot be started again here"); }
#endif
_Static_assert(__builtin_offsetof(spawn_arg, regs) == 16, "entry.S dm_spawn_tramp");
void dm_guest_thread_again(void) { extern __thread void *t_gt_self; spawn_arg *a = t_gt_self; if (a && a->lent && dm_thread_mark_again) dm_thread_mark_again((uint8_t *)a - __builtin_offsetof(host_thread, sa)); }   // called by a body that can be started again at any time from its beginning
__thread void *t_gt_self;
void dm_spawn_body(spawn_arg *a) { dm_thread_mark_host(); t_gt_self = a; a->fn(a->arg); }
void dm_guest_thread_resume(void *tt) { dm_spawn_resume(&((host_thread *)tt)->sa); }   // on a pthread that has taken the thread's identity (hle_thread.c ss_host_main)
void *dm_guest_thread_spawn(void (*fn)(void *), void *arg, int prio, size_t stack_size) {
    stack_size = (stack_size + 0xfff) & ~(size_t)0xfff;
    host_thread *t = dm_lend ? dm_lend(sizeof *t) : NULL; if (t) { memset(t, 0, sizeof *t); t->sa.lent = 1; } else t = calloc(1, sizeof *t);   // ThreadType is first, 0x1c0 bytes with headroom
    if (!t) die("host guest thread: allocation failed");
    t->sa.fn = fn; t->sa.arg = arg; fn = dm_spawn_tramp; arg = &t->sa;
    // CreateThread borrows this range through MapMemory. Host malloc has no
    // guest backing/state (the audio worker failed here in Tears of the Kingdom).
    // Use SDK malloc, retaining the raw pointer until DestroyThread copies back.
    t->stack_alloc = ((void *(*)(size_t))need("malloc"))(stack_size + 0xfff);
    if (!t->stack_alloc) die("host guest thread: stack allocation failed");
    void *stack = (void *)(((uintptr_t)t->stack_alloc + 0xfff) & ~(uintptr_t)0xfff);
    int rc = ((create_fn)need("_ZN2nn2os12CreateThreadEPNS0_10ThreadTypeEPFvPvES3_S3_mi"))(t->tt, fn, arg, stack, stack_size, prio);
    if (rc) die("host guest thread: CreateThread failed %#x", rc);
    ((tt_fn)need("_ZN2nn2os11StartThreadEPNS0_10ThreadTypeE"))(t->tt);
    return t;
}
void dm_guest_thread_join(void *tt) {
    ((tt_fn)need("_ZN2nn2os10WaitThreadEPNS0_10ThreadTypeE"))(tt);
    ((tt_fn)need("_ZN2nn2os13DestroyThreadEPNS0_10ThreadTypeE"))(tt);
    host_thread *t = tt;
    ((void (*)(void *))need("free"))(t->stack_alloc);
    if (!dm_lend_free || !dm_lend_free(t)) free(t);
}

static struct { int malloc_ok, lock_owned, handle; } g_st;
static void selftest_body(void *arg) {
    (void)arg;
    void *(*gmalloc)(size_t) = need("malloc"); void (*gfree)(void *) = need("free");
    void *p = gmalloc(4096); if (p) { memset(p, 0x5a, 4096); gfree(p); g_st.malloc_ok = 1; }
    uint8_t mtx[0x40] __attribute__((aligned(16))) = {0};           // nn::os::MutexType (0x20 bytes, with headroom)
    ((void (*)(void *, int, int))need("_ZN2nn2os15InitializeMutexEPNS0_9MutexTypeEbi"))(mtx, 0, 0);
    ((void (*)(void *))need("_ZN2nn2os9LockMutexEPNS0_9MutexTypeE"))(mtx);
    g_st.lock_owned = ((int (*)(const void *))need("_ZN2nn2os28IsMutexLockedByCurrentThreadEPKNS0_9MutexTypeE"))(mtx) & 1;
    ((void (*)(void *))need("_ZN2nn2os11UnlockMutexEPNS0_9MutexTypeE"))(mtx);
    uint32_t thr_cur_handle(void); g_st.handle = (int)thr_cur_handle();
}
static void park_body(void *arg) { (void)arg; for (;;) sleep(3600); }   // resident (=2): simulates the pre-decode thread staying alive for the whole run, occupying the handle
void dm_guest_spawn_selftest(void) {
    const char *e = getenv("DM_GUEST_SPAWN_TEST"); if (!e) return;
    if (atoi(e) == 2) { dm_guest_thread_spawn(park_body, NULL, 16, 16 << 10); LOG("host guest thread self-check: start a resident thread (later game thread handles shift up by one)"); }
    void *tt = dm_guest_thread_spawn(selftest_body, NULL, 16, 64 << 10);
    dm_guest_thread_join(tt);
    uint32_t thr_cur_handle(void); int mine = (int)thr_cur_handle();
    int ok = g_st.malloc_ok && g_st.lock_owned && g_st.handle && g_st.handle != mine;
    LOG("%shost guest thread self-check: SDK malloc/free %s; mutex owner is this thread %s; thread handle %#x (main thread %#x)", ok ? "" : "[RED] ",
        g_st.malloc_ok ? "ok" : "broken", g_st.lock_owned ? "yes" : "no", g_st.handle, mine);
}
