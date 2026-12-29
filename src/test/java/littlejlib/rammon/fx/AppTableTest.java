package littlejlib.rammon.fx;

import littlejlib.rammon.pc.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;

import java.time.Instant;
import java.util.*;
import java.util.regex.PatternSyntaxException;

import static org.junit.jupiter.api.Assertions.*;

class AppTableTest {

    static Pc pc;

    @BeforeAll static void read(@TempDir Path dir) throws IOException { try (var source = new SketchPc("normal", dir)) { pc = source.read(); } }

    @Test void onlyTheMatchingAppsAndAnAlternativeThatMatchesNothingIsNamed() {
        var t = AppTable.of(pc, AppFilter.of("BROWSER|mail|editr"), Map.of());
        assertEquals(List.of("browser", "mail"), t.rows().stream().map(AppRow::app).toList(), "the biggest in RAM first, letter case aside");
        assertEquals(List.of("editr"), t.unmatched());
        assertEquals("editor", t.near().get("editr"));
        var ram = pc.at(Figures.RAM);
        assertEquals(t.rows().get(0).values()[ram] + t.rows().get(1).values()[ram], t.sum().values()[ram], 1);
        assertEquals(t.rows().get(0).processes() + t.rows().get(1).processes(), t.sum().processes());
        assertEquals(0, t.sum().workingSet(), "shared memory is not added up");
    }

    @Test void aTrimOfTheLastHourIsTold() {
        var browser = pc.apps().get("browser").getFirst().pid();
        var mail = pc.apps().get("mail").getFirst().pid();
        var now = pc.read().at();
        var t = AppTable.of(pc, AppFilter.of("browser|mail"), Map.of(browser, now.minusSeconds(60), mail, now.minusSeconds(7200)));
        assertEquals(Arrays.asList(now.minusSeconds(60), null), t.rows().stream().map(AppRow::trimmed).toList());
    }

    @Test void theAlternativesAreOnlyThoseOutsideBrackets() {
        var f = AppFilter.of("a(b|c)|[|]|d\\|e|zzz");
        assertEquals(List.of("a(b|c)", "[|]", "d\\|e", "zzz"), f.unmatched(List.of("x")));
        assertThrows(PatternSyntaxException.class, () -> AppFilter.of("whatsapp|("));
    }
}
