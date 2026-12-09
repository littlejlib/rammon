package littlejlib.rammon.mac;

/// Native macOS dialogs and notifications. Texts travel as arguments, never inside the script.
final class Dialog {

    static boolean confirm(String text, String go) {
        return Sh.run("osascript", "-e", "on run argv", "-e", "activate",
            "-e", "display dialog (item 1 of argv) with title \"rammon\" buttons {\"Cancel\", (item 2 of argv)} cancel button \"Cancel\" default button \"Cancel\"",
            "-e", "end run", text, go).exit() == 0;
    }

    static void tell(String text) {
        Sh.run("osascript", "-e", "on run argv", "-e", "activate",
            "-e", "display dialog (item 1 of argv) with title \"rammon\" buttons {\"OK\"} default button \"OK\"", "-e", "end run", text);
    }

    static void notify(String title, String text) {
        Sh.run("osascript", "-e", "on run argv", "-e", "display notification (item 2 of argv) with title (item 1 of argv)", "-e", "end run", title, text);
    }
}
