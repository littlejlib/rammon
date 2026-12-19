package littlejlib.rammon.fx;

import java.util.List;

/// A line of the list: an app (pid 0 when it has several processes), one of its processes, or a folder with the steps that lead to it.
/// `text` is what each column shows, `most` whether nobody has more, `share` how long the bar under the sorted figure is, 0 to 1.
record ListRow(String app, String label, long pid, List<String> folder, List<String> text, List<Boolean> most, double share) {

    boolean process() { return pid != 0 && !label.equals(app); }
}
