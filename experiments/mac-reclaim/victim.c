// An idle app holding memory. "listen" also drops a cache of the same size when macOS reports memory pressure.
#include <dispatch/dispatch.h>
#include <signal.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/mman.h>
#include <time.h>
#include <unistd.h>

static char *keep, *cache;
static size_t size;

static char *fill(size_t n) {
    char *p = mmap(NULL, n, PROT_READ | PROT_WRITE, MAP_ANON | MAP_PRIVATE, -1, 0);
    if (p == MAP_FAILED) { perror("mmap"); exit(1); }
    size_t page = (size_t)getpagesize();
    // half random, half repeated bytes: compresses about 2:1, like ordinary app data
    for (size_t i = 0; i < n; i += page) {
        arc4random_buf(p + i, page / 2);
        memset(p + i + page / 2, 7, page / 2);
    }
    return p;
}

static double now(void) {
    struct timespec t;
    clock_gettime(CLOCK_MONOTONIC, &t);
    return t.tv_sec * 1e3 + t.tv_nsec / 1e6;
}

static void touch(void) {
    double start = now();
    volatile long sum = 0;
    for (size_t i = 0; i < size; i += (size_t)getpagesize()) sum += keep[i];
    printf("wake_ms %.0f\n", now() - start);
}

int main(int argc, char **argv) {
    if (argc < 3) { fprintf(stderr, "victim <MB> plain|listen\n"); return 2; }
    setvbuf(stdout, NULL, _IOLBF, 0);
    size = (size_t)atoi(argv[1]) << 20;
    keep = fill(size);
    signal(SIGUSR1, SIG_IGN);
    dispatch_queue_t q = dispatch_queue_create("victim", NULL);
    dispatch_source_t wake = dispatch_source_create(DISPATCH_SOURCE_TYPE_SIGNAL, SIGUSR1, 0, q);
    dispatch_source_set_event_handler(wake, ^{ touch(); });
    dispatch_resume(wake);
    if (!strcmp(argv[2], "listen")) {
        cache = fill(size);
        dispatch_source_t mp = dispatch_source_create(DISPATCH_SOURCE_TYPE_MEMORYPRESSURE, 0,
                DISPATCH_MEMORYPRESSURE_WARN | DISPATCH_MEMORYPRESSURE_CRITICAL, q);
        dispatch_source_set_event_handler(mp, ^{
            printf("pressure_event %lu\n", dispatch_source_get_data(mp));
            if (cache) { munmap(cache, size); cache = NULL; }
        });
        dispatch_resume(mp);
    }
    printf("ready\n");
    dispatch_main();
}
