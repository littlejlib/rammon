package littlejlib.rammon.win;

import littlejlib.rammon.run.Work;

import java.lang.foreign.*;
import java.lang.invoke.MethodHandle;
import java.util.*;

import static java.lang.foreign.ValueLayout.*;

/// This process and everything it starts, as one Windows job. Joining the job before starting the work means no child can slip out.
/// If this process dies, Windows ends the others: work must not run on unguarded, nor stay paused for ever.
public final class WinJob implements Work {

    static final int PROCESS_IDS = 3, LIMITS = 9, LIMITS_BYTES = 144, LIMIT_FLAGS = 16, END_WITH_ME = 0x2000, SUSPEND_RESUME = 0x800, ROOM = 4096;

    static final MethodHandle CREATE = fn("kernel32", "CreateJobObjectW", ADDRESS, ADDRESS, ADDRESS),
        ASSIGN = fn("kernel32", "AssignProcessToJobObject", JAVA_INT, ADDRESS, ADDRESS),
        SET = fn("kernel32", "SetInformationJobObject", JAVA_INT, ADDRESS, JAVA_INT, ADDRESS, JAVA_INT),
        QUERY = fn("kernel32", "QueryInformationJobObject", JAVA_INT, ADDRESS, JAVA_INT, ADDRESS, JAVA_INT, ADDRESS),
        ME = fn("kernel32", "GetCurrentProcess", ADDRESS),
        OPEN = fn("kernel32", "OpenProcess", ADDRESS, JAVA_INT, JAVA_INT, JAVA_INT),
        CLOSE = fn("kernel32", "CloseHandle", JAVA_INT, ADDRESS),
        SUSPEND = fn("ntdll", "NtSuspendProcess", JAVA_INT, ADDRESS),
        RESUME = fn("ntdll", "NtResumeProcess", JAVA_INT, ADDRESS);

    final MemorySegment job;
    final Map<Long, MemorySegment> paused = new HashMap<>();

    public WinJob() {
        try {
            job = (MemorySegment) CREATE.invokeExact(MemorySegment.NULL, MemorySegment.NULL);
            if (job.equals(MemorySegment.NULL)) throw new IllegalStateException("Windows did not create a job for the work");
            endWithMe(true);
            if ((int) ASSIGN.invokeExact(job, (MemorySegment) ME.invokeExact()) == 0)
                throw new IllegalStateException("Windows did not let rammon guard its own child processes here");
        } catch (Throwable t) { throw fail(t); }
    }

    void endWithMe(boolean on) throws Throwable {
        try (var arena = Arena.ofConfined()) {
            var limits = arena.allocate(LIMITS_BYTES, 8);
            limits.set(JAVA_INT, LIMIT_FLAGS, on ? END_WITH_ME : 0);
            if ((int) SET.invokeExact(job, LIMITS, limits, LIMITS_BYTES) == 0) throw new IllegalStateException("Windows refused the job's limits");
        }
    }

    /// Asks again until a pass finds nobody new, because a process may start another while it is being paused.
    @Override public void pause() {
        for (var found = true; found; ) {
            found = false;
            for (var pid : others()) {
                if (paused.containsKey(pid)) continue;
                try {
                    var process = (MemorySegment) OPEN.invokeExact(SUSPEND_RESUME, 0, pid.intValue());
                    if (process.equals(MemorySegment.NULL)) continue;
                    if ((int) SUSPEND.invokeExact(process) == 0) {
                        paused.put(pid, process);
                        found = true;
                    } else closeHandle(process);
                } catch (Throwable t) { throw fail(t); }
            }
        }
    }

    @Override public void resume() {
        paused.values().forEach(process -> {
            try {
                var status = (int) RESUME.invokeExact(process);
                closeHandle(process);
            } catch (Throwable t) { throw fail(t); }
        });
        paused.clear();
    }

    @Override public void close() {
        resume();
        try { endWithMe(false); } catch (Throwable t) { throw fail(t); }
    }

    List<Long> others() {
        try (var arena = Arena.ofConfined()) {
            var bytes = 8 + ROOM * 8;
            var list = arena.allocate(bytes, 8);
            if ((int) QUERY.invokeExact(job, PROCESS_IDS, list, bytes, MemorySegment.NULL) == 0) throw new IllegalStateException("Windows did not list the work's processes");
            var me = ProcessHandle.current().pid();
            var out = new ArrayList<Long>();
            for (var i = 0; i < list.get(JAVA_INT, 4); i++) {
                var pid = list.get(JAVA_LONG, 8 + i * 8L);
                if (pid != me) out.add(pid);
            }
            return out;
        } catch (Throwable t) { throw fail(t); }
    }

    static void closeHandle(MemorySegment handle) throws Throwable { var closed = (int) CLOSE.invokeExact(handle); }

    static MethodHandle fn(String library, String name, MemoryLayout result, MemoryLayout... args) {
        return Linker.nativeLinker().downcallHandle(SymbolLookup.libraryLookup(library, Arena.global()).find(name).orElseThrow(), FunctionDescriptor.of(result, args));
    }

    static RuntimeException fail(Throwable t) {
        if (t instanceof Error e) throw e;
        return t instanceof RuntimeException r ? r : new IllegalStateException(t);
    }
}
