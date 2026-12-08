package littlejlib.rammon.web.page;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static luvs.CssRules.rules;

/** Run by the build: gathers each component's styles into page.css. luvs never reaches the browser or the app. */
public final class WriteCss {

    public static void main(String[] args) throws IOException {
        var css = rules(Shell.styles(), Crumbs.styles(), Treemap.styles(), SideList.styles()).toString();
        Files.writeString(Files.createDirectories(Path.of(args[0])).resolve("page.css"), css);
    }
}
