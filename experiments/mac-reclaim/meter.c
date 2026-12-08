// Prints, in MB: resident and footprint summed over the given pids, then system free, compressor, swap, and pressure level.
#include <libproc.h>
#include <mach/mach.h>
#include <stdio.h>
#include <stdlib.h>
#include <sys/sysctl.h>

int main(int argc, char **argv) {
    unsigned long long resident = 0, footprint = 0;
    for (int i = 1; i < argc; i++) {
        struct rusage_info_v2 u;
        if (proc_pid_rusage(atoi(argv[i]), RUSAGE_INFO_V2, (rusage_info_t *)&u) == 0) {
            resident += u.ri_resident_size;
            footprint += u.ri_phys_footprint;
        }
    }
    vm_statistics64_data_t vm;
    mach_msg_type_number_t n = HOST_VM_INFO64_COUNT;
    host_statistics64(mach_host_self(), HOST_VM_INFO64, (host_info64_t)&vm, &n);
    struct xsw_usage swap = {0};
    size_t len = sizeof swap;
    sysctlbyname("vm.swapusage", &swap, &len, NULL, 0);
    int level = 0;
    len = sizeof level;
    sysctlbyname("kern.memorystatus_vm_pressure_level", &level, &len, NULL, 0);
    unsigned long long page = vm_kernel_page_size;
    printf("%llu\t%llu\t%llu\t%llu\t%llu\t%d\n", resident >> 20, footprint >> 20,
            (vm.free_count * page) >> 20, (vm.compressor_page_count * page) >> 20,
            (unsigned long long)swap.xsu_used >> 20, level);
    return 0;
}
