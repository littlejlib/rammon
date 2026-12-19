package littlejlib.rammon.pc;

import littlejlib.rammon.*;
import littlejlib.rammon.journal.*;
import littlejlib.rammon.picture.Node;

import java.time.Instant;
import java.util.*;

/// Everything read at one moment, before it is put together. `values` holds each process's figures in the order of `columns`,
/// `ramTree` all installed RAM, `folders` what fills the system disk (empty when it was never scanned), `scanned` when that was.
public record Reading(Instant at, MemoryStats ram, Swap swap, Vitals vitals, int processors, List<ProcessInfo> processes, List<Column> columns,
    Map<Long, double[]> values, Map<Long, String> roles, Node ramTree, List<Node> folders, Instant scanned) {}
