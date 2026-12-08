package littlejlib.rammon.picture.win;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BrowserPagesTest {

    @Test void processesAreNamedByTabOrExtensionAndEmptyOnesLeftAlone() {
        var json = """
            [ {"pid": 7, "clientId": 1, "tabs": [{"title": "Garden \\"notes\\"", "url": "https://example.org/a"},
                 {"title": "", "url": "https://example.net/"}], "frames": [], "extensions": []},
              {"pid": 8, "clientId": 2, "tabs": [], "frames": [], "extensions": ["Sample Extension"]},
              {"pid": 9, "clientId": 3, "tabs": [], "frames": [], "extensions": []} ]
            """;
        assertEquals(Map.of(7L, "page: Garden \"notes\" +1 more", 8L, "extension: Sample Extension"), BrowserPages.labels(json));
    }
}
