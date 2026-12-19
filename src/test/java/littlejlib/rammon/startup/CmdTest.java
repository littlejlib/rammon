package littlejlib.rammon.startup;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CmdTest {

    @Test void anEncodingThisBuildDoesNotCarryIsReadAsLatin1() {
        assertEquals(StandardCharsets.ISO_8859_1, Cmd.charset("no-such-encoding"));
        assertEquals(StandardCharsets.UTF_8, Cmd.charset("UTF-8"));
    }
}
