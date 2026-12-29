package littlejlib.rammon.picture;

import littlejlib.rammon.journal.ProcessInfo;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static littlejlib.rammon.picture.Kind.*;

/** The whole of installed RAM as a tree, so nothing can hide: what no figure explains gets its own block. */
public final class Breakdown {

    public static final String COMPRESSION = "Memory Compression";

    public static Node of(PhysicalMemory m, List<ProcessInfo> processes, Function<ProcessInfo, String> role) {
        return of(m, processes, role, Map.of());
    }

    public static Node of(PhysicalMemory m, List<ProcessInfo> processes, Function<ProcessInfo, String> role, Map<Long, String> sessions) {
        var compressed = processes.stream().filter(p -> p.name().equals(COMPRESSION)).mapToLong(ProcessInfo::workingSet).sum();
        var apps = Apps.group(processes.stream().filter(p -> p.pid() != 0 && !p.name().equals(COMPRESSION)).toList(), role, sessions);
        var windows = Node.group("Windows and drivers", WINDOWS, "in no app list", List.of(
            Node.leaf("Kernel, stays in RAM", m.nonPagedPool(), WINDOWS, "non-paged pool"),
            Node.leaf("Kernel, pageable", m.pagedPoolResident(), WINDOWS, "paged pool in RAM"),
            Node.leaf("Drivers and kernel code", m.driversAndKernel(), WINDOWS, ""),
            Node.leaf("Compressed memory", compressed, WINDOWS, "app memory squeezed"),
            Node.leaf("File cache in use", m.fileCache(), WINDOWS, "")));
        var rest = m.usable() - apps.bytes() - windows.bytes() - m.modified() - m.standby() - m.free();
        return Node.group("Installed RAM", ALL, "", List.of(apps, windows,
            Node.leaf("Shared and unaccounted", rest, SHARED, "program code shared between apps, page tables, driver buffers"),
            Node.leaf("Waiting to be saved", m.modified(), CACHE, "modified pages"),
            Node.leaf("Cache, reusable at once", m.standby(), CACHE, "standby"),
            Node.leaf("Free", m.free(), FREE, ""),
            Node.leaf("Reserved by hardware", m.installed() - m.usable(), RESERVED, "")));
    }
}
