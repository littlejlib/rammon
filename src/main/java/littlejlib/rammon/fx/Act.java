package littlejlib.rammon.fx;

import javafx.scene.input.KeyCode;

/// Something the window can do: its key, how the legend says it, and what it does. The legend and the keys are made from the same list, so the
/// legend cannot promise a key that does nothing. `code` null is a hint about keys that need no explaining twice.
record Act(KeyCode code, String text, Runnable run) {

    static Act hint(String text) { return new Act(null, text, null); }
}
