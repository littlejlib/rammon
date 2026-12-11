package littlejlib.rammon.journal.win;

import littlejlib.rammon.journal.CpuReading;

import java.lang.foreign.*;
import java.lang.invoke.MethodHandle;
import java.util.HashMap;

import static java.lang.foreign.ValueLayout.*;

/** CPU times of every process and of the machine, and the clock, with no elevation. 64-bit layout. */
public final class WinCpuProbe {

    static final int PROCESSOR_PERFORMANCE = 8, PROCESSOR_POWER_INFORMATION = 11;
    static final int USER_TIME = 40, KERNEL_TIME = 48;
    static final int CORE_RECORD = 48, IDLE = 0, KERNEL = 8, USER = 16, DPC = 24, INTERRUPT = 32;
    static final int POWER_RECORD = 24, MAX_MHZ = 4, CURRENT_MHZ = 8, LIMIT_MHZ = 12;

    static final MethodHandle POWER = Linker.nativeLinker().downcallHandle(
        SymbolLookup.libraryLookup("powrprof", Arena.global()).find("CallNtPowerInformation").orElseThrow(),
        FunctionDescriptor.of(JAVA_INT, JAVA_INT, ADDRESS, JAVA_INT, ADDRESS, JAVA_INT));

    final SystemQuery processes = new SystemQuery(WinProcessProbe.PROCESS_INFORMATION), machine;
    final int cores = Runtime.getRuntime().availableProcessors();

    public WinCpuProbe() { machine = new SystemQuery(PROCESSOR_PERFORMANCE, cores * CORE_RECORD); }

    public CpuReading read() {
        var user = new HashMap<Long, Long>(512);
        var kernel = new HashMap<Long, Long>(512);
        var list = processes.read(buffer -> {
            var infos = WinProcessProbe.parse(buffer);
            var offset = 0L;
            for (var i = 0; i < infos.size(); i++) {
                var entry = buffer.asSlice(offset);
                user.put(infos.get(i).pid(), entry.get(JAVA_LONG, USER_TIME));
                kernel.put(infos.get(i).pid(), entry.get(JAVA_LONG, KERNEL_TIME));
                offset += entry.get(JAVA_INT, 0);
            }
            return infos;
        });
        var t = machine.read(buffer -> sum(buffer, cores));
        var clock = clock();
        return new CpuReading(System.nanoTime(), cores, list, user, kernel, t[0], t[1], t[2], t[3], t[4], clock[0], clock[1], clock[2]);
    }

    static long[] sum(MemorySegment buffer, int cores) {
        var t = new long[5];
        for (var c = 0; c < cores; c++) {
            var at = (long) c * CORE_RECORD;
            t[0] += buffer.get(JAVA_LONG, at + IDLE);
            t[1] += buffer.get(JAVA_LONG, at + KERNEL);
            t[2] += buffer.get(JAVA_LONG, at + USER);
            t[3] += buffer.get(JAVA_LONG, at + DPC);
            t[4] += buffer.get(JAVA_LONG, at + INTERRUPT);
        }
        return t;
    }

    /** Current clock, maximum clock and the limit the system now allows (below the maximum when throttled), averaged over cores. */
    int[] clock() {
        try (var arena = Arena.ofConfined()) {
            var size = cores * POWER_RECORD;
            var out = arena.allocate(size, 8);
            if ((int) POWER.invokeExact(PROCESSOR_POWER_INFORMATION, MemorySegment.NULL, 0, out, size) != 0) return new int[3];
            var r = new long[3];
            for (var c = 0; c < cores; c++) {
                r[0] += Integer.toUnsignedLong(out.get(JAVA_INT, (long) c * POWER_RECORD + CURRENT_MHZ));
                r[1] += Integer.toUnsignedLong(out.get(JAVA_INT, (long) c * POWER_RECORD + MAX_MHZ));
                r[2] += Integer.toUnsignedLong(out.get(JAVA_INT, (long) c * POWER_RECORD + LIMIT_MHZ));
            }
            return new int[] {(int) (r[0] / cores), (int) (r[1] / cores), (int) (r[2] / cores)};
        } catch (RuntimeException | Error e) { throw e; }
        catch (Throwable t) { throw new IllegalStateException(t); }
    }
}
