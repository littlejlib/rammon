package littlejlib.rammon.cli;

import littlejlib.rammon.journal.ProcessInfo;

import java.util.*;

/// Which processes of an app may be trimmed, and why the others are left alone.
record TrimPlan(List<ProcessInfo> chosen, Map<ProcessInfo, String> skipped) {

    static final Set<String> PROTECTED = Set.of("system", "registry", "memory compression", "secure system", "smss", "csrss", "wininit",
        "services", "lsass", "winlogon", "svchost", "dwm", "explorer", "fontdrvhost", "audiodg", "sihost",
        "msmpeng", "mpdefendercoreservice", "nissrv", "securityhealthservice", "rammon");

    /// The app's processes and what they started; empty when no process has that name.
    static List<ProcessInfo> tree(List<ProcessInfo> all, String app) {
        var found = new LinkedHashMap<Long, ProcessInfo>();
        all.stream().filter(p -> p.pid() != 0 && Apps.name(p).equals(app)).forEach(p -> found.put(p.pid(), p));
        for (var grew = !found.isEmpty() && !PROTECTED.contains(app); grew; ) {
            grew = false;
            for (var p : all) {
                var parent = found.get(p.parentPid());
                if (parent != null && !found.containsKey(p.pid()) && !p.started().isBefore(parent.started())) {
                    found.put(p.pid(), p);
                    grew = true;
                }
            }
        }
        return List.copyOf(found.values());
    }

    static Set<Long> ancestors(List<ProcessInfo> all, long pid) {
        var byPid = new HashMap<Long, ProcessInfo>();
        all.forEach(p -> byPid.put(p.pid(), p));
        var found = new HashSet<Long>();
        for (var p = byPid.get(pid); p != null && found.add(p.pid()); ) {
            var parent = byPid.get(p.parentPid());
            p = parent != null && !parent.started().isAfter(p.started()) ? parent : null;
        }
        return found;
    }

    static TrimPlan of(List<ProcessInfo> all, String app, long foreground, long self, Set<String> never) {
        var inUse = ancestors(all, self);
        var front = all.stream().filter(p -> p.pid() == foreground).map(Apps::name).findFirst().orElse(null);
        var frontPids = new HashSet<Long>();
        if (front != null && !PROTECTED.contains(front)) tree(all, front).forEach(p -> frontPids.add(p.pid()));
        var chosen = new ArrayList<ProcessInfo>();
        var skipped = new LinkedHashMap<ProcessInfo, String>();
        var asked = tree(all, app);
        if (never.contains(app)) asked = asked.stream().filter(p -> Apps.name(p).equals(app)).toList();
        for (var p : asked) {
            var name = Apps.name(p);
            if (PROTECTED.contains(name)) skipped.put(p, "system, security or rammon itself");
            else if (never.contains(name)) skipped.put(p, "in your never-trim list");
            else if (inUse.contains(p.pid())) skipped.put(p, "this command runs inside it");
            else if (frontPids.contains(p.pid())) skipped.put(p, "the app in front");
            else chosen.add(p);
        }
        return new TrimPlan(chosen, skipped);
    }
}
