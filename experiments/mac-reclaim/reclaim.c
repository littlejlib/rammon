// pageout|deactivate <pid...>: ask the kernel to move another process's private memory out of RAM.
// squeeze: allocate until the system reports memory pressure, then release it all.
// Nothing here discards data in another process.
#include <mach/mach.h>
#include <mach/mach_error.h>
#include <mach/mach_vm.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/mman.h>
#include <sys/sysctl.h>
#include <unistd.h>

static void evict(int pid, int pageout) {
    task_t task;
    kern_return_t kr = task_for_pid(mach_task_self(), pid, &task);
    if (kr != KERN_SUCCESS) {
        printf("pid %d: task_for_pid refused: %s (%d)\n", pid, mach_error_string(kr), kr);
        return;
    }
    mach_vm_address_t at = 0;
    mach_vm_size_t len = 0, done = 0;
    int ok = 0, failed = 0;
    kern_return_t first = KERN_SUCCESS;
    for (;; at += len) {
        natural_t depth = 99;
        vm_region_submap_info_data_64_t info;
        mach_msg_type_number_t n = VM_REGION_SUBMAP_INFO_COUNT_64;
        if (mach_vm_region_recurse(task, &at, &len, &depth, (vm_region_recurse_info_t)&info, &n) != KERN_SUCCESS) break;
        if (!(info.protection & VM_PROT_WRITE) || (info.share_mode != SM_PRIVATE && info.share_mode != SM_COW)) continue;
        kr = pageout ? mach_vm_behavior_set(task, at, len, VM_BEHAVIOR_PAGEOUT)
                     : mach_vm_msync(task, at, len, VM_SYNC_DEACTIVATE);
        if (kr == KERN_SUCCESS) { ok++; done += len; }
        else { failed++; if (first == KERN_SUCCESS) first = kr; }
    }
    printf("pid %d: %d regions accepted (%llu MB), %d refused%s%s\n", pid, ok, done >> 20, failed,
            failed ? ": " : "", failed ? mach_error_string(first) : "");
    mach_port_deallocate(mach_task_self(), task);
}

static void squeeze(void) {
    uint64_t ram = 0;
    size_t len = sizeof ram;
    sysctlbyname("hw.memsize", &ram, &len, NULL, 0);
    size_t chunk = 256u << 20;
    int max = (int)(ram * 9 / 10 / chunk), count = 0, level = 0;
    char **held = calloc((size_t)max, sizeof *held);
    for (; count < max; count++) {
        len = sizeof level;
        sysctlbyname("kern.memorystatus_vm_pressure_level", &level, &len, NULL, 0);
        if (level >= 2) break;
        char *p = mmap(NULL, chunk, PROT_READ | PROT_WRITE, MAP_ANON | MAP_PRIVATE, -1, 0);
        if (p == MAP_FAILED) break;
        arc4random_buf(p, chunk);
        held[count] = p;
        usleep(100000);
    }
    printf("squeeze: held %d MB, pressure level %d\n", count * 256, level);
    sleep(5);
    for (int i = 0; i < count; i++) munmap(held[i], chunk);
}

int main(int argc, char **argv) {
    if (argc >= 2 && !strcmp(argv[1], "squeeze")) { squeeze(); return 0; }
    if (argc < 3) { fprintf(stderr, "reclaim pageout|deactivate <pid...> | squeeze\n"); return 2; }
    for (int i = 2; i < argc; i++) evict(atoi(argv[i]), !strcmp(argv[1], "pageout"));
    return 0;
}
