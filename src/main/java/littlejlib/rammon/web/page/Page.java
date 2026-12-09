package littlejlib.rammon.web.page;

import luvtea.App;
import org.teavm.jso.ajax.XMLHttpRequest;
import org.teavm.jso.browser.Window;
import org.teavm.jso.dom.events.KeyboardEvent;

/** The browser side of `rammon web`, compiled to page.js. */
public final class Page {

    static final int REFRESH_MILLIS = 5000;

    static final State state = new State();
    static App app;

    public static void main(String[] args) {
        var document = Window.current().getDocument();
        app = App.mount(document.getElementById("app"), () -> Shell.view(state));
        document.addEventListener("keydown", (KeyboardEvent e) -> key(e));
        load();
        Window.setInterval(Page::load, REFRESH_MILLIS);
    }

    /** Asked even while paused, so the server knows the page is still open. */
    static void load() {
        var request = new XMLHttpRequest();
        request.open("GET", "data");
        request.setOnReadyStateChange(() -> {
            if (request.getReadyState() != XMLHttpRequest.DONE) return;
            var ok = request.getStatus() == 200;
            app.update(() -> {
                if (!ok) state.status = "rammon has stopped serving: run `rammon web` again. The figures below are old.";
                else if (!state.paused || state.root == null) {
                    state.root = Tree.parse(request.getResponseText());
                    state.status = "live, every " + REFRESH_MILLIS / 1000 + " s";
                }
            });
        });
        request.send();
    }

    static void key(KeyboardEvent e) {
        if (e.isCtrlKey() || e.isAltKey() || e.isMetaKey()) return;
        var key = e.getKey();
        var known = true;
        switch (key) {
            case "ArrowRight", "ArrowDown" -> app.update(() -> state.move(1));
            case "ArrowLeft", "ArrowUp" -> app.update(() -> state.move(-1));
            case "Enter" -> app.update(() -> state.zoom(state.selected));
            case "Backspace", "Escape" -> app.update(() -> state.out(1));
            case "Home" -> app.update(() -> state.out(state.path.size()));
            case "p", "P" -> app.update(() -> {
                state.paused = !state.paused;
                state.status = state.paused ? "paused (P to resume)" : "live";
            });
            case "r", "R" -> {
                state.paused = false;
                load();
            }
            case "n", "N" -> namePages();
            case "l", "L" -> app.update(() -> {
                state.out(state.path.size());
                state.zoom("Apps");
            });
            default -> known = number(key);
        }
        if (known) e.preventDefault();
    }

    /** On request only: cdpgate may ask the user to approve first. */
    static void namePages() {
        app.update(() -> state.status = "naming browser pages: approve the cdpgate window if it appears…");
        var request = new XMLHttpRequest();
        request.open("GET", "pages");
        request.setOnReadyStateChange(() -> {
            if (request.getReadyState() != XMLHttpRequest.DONE) return;
            app.update(() -> state.status = request.getResponseText());
            Window.setTimeout(Page::load, 4000);
        });
        request.send();
    }

    static boolean number(String key) {
        if (key.length() != 1 || key.charAt(0) < '1' || key.charAt(0) > '9' || state.root == null) return false;
        var children = state.current().children();
        var i = key.charAt(0) - '1';
        if (i < children.size()) app.update(() -> state.zoom(children.get(i).label()));
        return true;
    }
}
