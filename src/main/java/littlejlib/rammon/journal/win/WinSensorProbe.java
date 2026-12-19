package littlejlib.rammon.journal.win;

import littlejlib.rammon.journal.*;

import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.util.*;

/** CPU (since the previous read), GPU and volume sensors for the journal. A read takes about a second because of the GPU counters. */
public final class WinSensorProbe implements SensorProbe {

    static final int BUSY_KEPT = 8;

    final WinCpuProbe cpu = new WinCpuProbe();
    final WinGpuProbe gpu = new WinGpuProbe();
    CpuReading previous;

    @Override public Sensors read() { return vitals().sensors(); }

    @Override public Vitals vitals() { return read(1000); }

    public Vitals read(long millis) { return sense(millis).vitals(); }

    /** Takes a little longer than `millis`, the time the rates are averaged over. */
    public synchronized Sensed sense(long millis) {
        var before = previous;
        if (before == null) before = cpu.read();
        var engines = WinPdhGpu.read(millis);
        var graphics = gpu.of(engines);
        var reading = WinThermal.read(Math.min(millis, 300), hottestDisk(), graphics.adapters().stream().anyMatch(a -> a.sensors().slowedByHeat()));
        var heat = reading.thermal();
        var now = cpu.read();
        previous = now;
        var use = CpuUse.between(before, now);
        var gpuByApp = new HashMap<String, Double>();
        graphics.apps().forEach(a -> gpuByApp.put(a.name(), a.percent()));
        var names = new LinkedHashSet<String>();
        use.apps().stream().filter(a -> a.cpu() >= 0.5).limit(BUSY_KEPT).forEach(a -> names.add(a.name()));
        graphics.apps().stream().filter(a -> a.percent() >= 5).limit(BUSY_KEPT).forEach(a -> names.add(a.name()));
        var cpuByApp = new HashMap<String, Double>();
        use.apps().forEach(a -> cpuByApp.put(a.name(), a.cpu()));
        var busy = names.stream().map(n -> new AppLoad(n, tenths(cpuByApp.getOrDefault(n, 0.0)), tenths(gpuByApp.getOrDefault(n, 0.0)))).toList();
        var busiest = graphics.adapters().stream().mapToDouble(a -> graphics.adapterPercent().getOrDefault(a.luid(), 0.0)).max().orElse(0);
        var temp = graphics.adapters().stream().filter(a -> a.vendor() != GpuAdapter.AMD || heat.cpuC() < 0).mapToInt(GpuAdapter::tempC).max().orElse(-1);
        return new Sensed(before, now, engines, new Vitals(new Sensors(tenths(use.total()), tenths(busiest), temp, use.mhz(), use.maxMhz(), busy, volumes(), heat),
            graphics, reading.diskLoad()));
    }

    static int hottestDisk() { return WinDiskTemp.read().values().stream().mapToInt(c -> c).max().orElse(-1); }

    static int tenths(double percent) { return (int) Math.round(percent * 10); }

    static List<Volume> volumes() {
        var out = new ArrayList<Volume>();
        for (var root : FileSystems.getDefault().getRootDirectories()) {
            try {
                var store = Files.getFileStore(root);
                if (store.getTotalSpace() > 0) out.add(new Volume(root.toString().replace("\\", ""), store.getUsableSpace(), store.getTotalSpace()));
            } catch (IOException | RuntimeException unavailable) { }
        }
        return out;
    }
}
