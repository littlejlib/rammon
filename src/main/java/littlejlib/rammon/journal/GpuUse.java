package littlejlib.rammon.journal;

import littlejlib.rammon.picture.AppGroups;

import java.util.*;
import java.util.stream.Collectors;

/// GPU use per app, the way CPU use is: every process of an app summed, busiest engine type named.
public record GpuUse(List<GpuAdapter> adapters, Map<String, Double> adapterPercent, List<AppGpu> apps) {

    public static GpuUse of(List<GpuAdapter> adapters, List<GpuEngine> engines, List<ProcessInfo> processes) {
        var names = adapters.stream().collect(Collectors.toMap(GpuAdapter::luid, GpuAdapter::name, (a, b) -> a));
        var byPid = engines.stream().collect(Collectors.groupingBy(GpuEngine::pid));
        var apps = AppGroups.of(processes).entrySet().stream().map(e -> app(e.getKey(), e.getValue(), byPid, names))
            .filter(a -> a.percent() >= 0.05).sorted(Comparator.comparingDouble(AppGpu::percent).reversed()).toList();
        var perType = engines.stream().collect(Collectors.groupingBy(GpuEngine::luid, Collectors.groupingBy(GpuEngine::type,
            Collectors.summingDouble(GpuEngine::percent))));
        var total = new LinkedHashMap<String, Double>();
        adapters.forEach(a -> total.put(a.luid(), perType.getOrDefault(a.luid(), Map.of()).values().stream().max(Double::compare).orElse(0.0)));
        return new GpuUse(adapters, total, apps);
    }

    /// Task Manager's rule: within one adapter the app's busiest engine type counts, then adapters add up.
    static AppGpu app(String name, List<ProcessInfo> ps, Map<Long, List<GpuEngine>> byPid, Map<String, String> names) {
        var perAdapter = ps.stream().flatMap(p -> byPid.getOrDefault(p.pid(), List.of()).stream())
            .collect(Collectors.groupingBy(GpuEngine::luid, Collectors.groupingBy(GpuEngine::type, Collectors.summingDouble(GpuEngine::percent))));
        var percent = 0.0;
        var engine = "";
        var adapter = "";
        var best = -1.0;
        for (var a : perAdapter.entrySet()) {
            var top = a.getValue().entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow();
            percent += top.getValue();
            if (top.getValue() > best) {
                best = top.getValue();
                engine = top.getKey();
                adapter = names.getOrDefault(a.getKey(), a.getKey());
            }
        }
        return new AppGpu(name, percent, engine, adapter);
    }
}
