package littlejlib.rammon.fx;

import littlejlib.rammon.pc.Pc;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/// The keys of the sketch, without a window.
class ViewTest {

    @TempDir Path dir;
    SketchPc source;
    Pc pc;
    View v;

    @BeforeEach void open() throws Exception {
        source = new SketchPc("normal", dir);
        pc = source.read();
        v = new View(source.folders()::parts);
        v.show(pc);
    }

    @AfterEach void close() { source.close(); }

    @Test void arrowsMoveTheFrameAndEnterFocusesAndBackspaceReturnsToTheSameFrame() {
        assertEquals("ram", v.framed);
        v.arrow(-1, 0);
        assertEquals("cpu", v.framed);
        v.arrow(0, 2);
        assertEquals("nvidia.load", v.framed);
        v.arrow(1, 0);
        v.enter();
        assertEquals("nvidia.memory", v.open);
        assertTrue(v.back());
        assertNull(v.open);
        assertEquals("nvidia.memory", v.framed);
        assertFalse(v.back(), "nothing to leave");
    }

    @Test void theFrameStopsAtTheEdges() {
        v.arrow(0, -5);
        assertEquals("ram", v.framed);
        v.arrow(0, 9);
        v.arrow(1, 0);
        assertEquals("disk.space", v.framed);
    }

    @Test void enterGoesIntoAnAppAndBackOut() {
        v.app = "java-build";
        v.focus("ram");
        assertEquals("java-build", v.block, "the chosen app is chosen in the map too");
        v.enter();
        assertEquals(6, v.node().size());
        assertEquals("java-build", v.target(), "its processes belong to it");
        v.back();
        assertEquals("java-build", v.block);
        v.choose("Windows");
        assertEquals("java-build", v.app, "Windows is no app, so the chosen app stays");
        assertNull(v.target(), "and nothing can be ended there");
    }

    @Test void theSameKeyGoesThroughTheGraphicsCardsAndTheDisk() {
        v.graphics();
        assertEquals("nvidia.memory", v.open, "the card that can run out comes first");
        v.graphics();
        assertEquals("nvidia.load", v.open);
        v.graphics();
        assertEquals("amd.memory", v.open);
        v.graphics();
        v.graphics();
        assertEquals("nvidia.memory", v.open);
        v.disk();
        assertTrue(v.onDisk());
        v.disk();
        assertEquals("disk.load", v.open);
        v.toggle();
        assertNull(v.open);
    }

    @Test void foldersGoAsDeepAsTheScan() {
        v.focus("disk.space");
        v.choose("Users");
        v.enter();
        v.choose("Videos");
        v.enter();
        assertEquals(java.util.List.of("Users", "Videos"), v.path);
        assertEquals(4, v.node().size(), "the files inside, read from the scan on the way");
        v.to(0);
        assertEquals("Users", v.block);
        v.to(-1);
        assertNull(v.open);
    }

    @Test void anAppThatEndedEndsTheWayIntoIt() {
        v.focus("ram");
        v.path.add("gone");
        v.show(pc);
        assertTrue(v.path.isEmpty());
        assertFalse(v.block.isEmpty());
    }
}
