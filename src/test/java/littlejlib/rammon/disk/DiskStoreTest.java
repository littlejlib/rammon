package littlejlib.rammon.disk;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class DiskStoreTest {

    @Test void foldersSumAndChildrenAreOneRangeBiggestFirst(@TempDir Path dir) throws IOException {
        var t = new TreeBuilder();
        var root = t.add(-1, "C:\\", 0, 0, 0, TreeBuilder.DIR);
        var a = t.add(root, "a", 0, 0, 0, TreeBuilder.DIR);
        var b = t.add(root, "b", 0, 0, 0, TreeBuilder.DIR);
        t.add(a, "small.txt", 10, 4096, 1, 0);
        t.add(b, "big.bin", 5000, 8192, 2, 0);
        t.add(b, "mid.bin", 100, 4096, 3, 0);
        t.add(root, "pagefile.sys", 100_000, 100_000, 4, TreeBuilder.WINDOWS_OWNED);
        var file = dir.resolve("x.rmdk");
        assertEquals(7, DiskStore.write(t, new DiskStore.Info(1, 2, 3, 4, 4, 3, 0), file));
        try (var s = DiskStore.open(file)) {
            assertEquals(116_384, s.allocated(0));
            assertEquals(3, s.childCount(0));
            assertEquals("pagefile.sys", s.name(s.firstChild(0)));
            assertEquals("b", s.name(s.firstChild(0) + 1));
            assertEquals("a", s.name(s.firstChild(0) + 2));
            var b2 = s.find("c:\\B");
            assertEquals(12288, s.allocated(b2));
            assertEquals("big.bin", s.name(s.firstChild(b2)));
            assertEquals("C:\\b\\big.bin", s.path(s.find("C:\\b\\BIG.bin")));
            assertEquals(-1, s.find("C:\\nope"));
            assertEquals(-1, s.find("D:\\b"));
            assertTrue((s.flags(s.firstChild(0)) & TreeBuilder.WINDOWS_OWNED) != 0);
            assertEquals(4, s.info().volumeFree());
        }
    }

    @Test void plainScanSkipsJunctionsAndCountsFiles(@TempDir Path dir) throws Exception {
        var real = Files.createDirectories(dir.resolve("real"));
        Files.write(real.resolve("f.bin"), new byte[5000]);
        Files.write(dir.resolve("g.txt"), new byte[10]);
        var link = dir.resolve("loop");
        var p = new ProcessBuilder("cmd", "/c", "mklink", "/J", link.toString(), dir.toString()).redirectErrorStream(true).start();
        p.getInputStream().readAllBytes();
        org.junit.jupiter.api.Assumptions.assumeTrue(p.waitFor() == 0 && Files.exists(link));
        var r = PlainScan.run(dir, null);
        assertEquals(2, r.info().files());
        var file = dir.resolve("..").resolve("scan-test-" + System.nanoTime() + ".rmdk").normalize();
        try {
            DiskStore.write(r.tree(), r.info(), file);
            try (var s = DiskStore.open(file)) {
                assertEquals(4096 * 2 + 4096, s.allocated(0));
                var loop = s.find(dir.resolve("loop").toString());
                assertTrue((s.flags(loop) & TreeBuilder.REPARSE) != 0);
                assertEquals(0, s.childCount(loop));
            }
        } finally { Files.deleteIfExists(file); }
    }

    @Test void onlyTheNewestTwoScansOfARootAreKept(@TempDir Path dir) throws Exception {
        var data = Files.createDirectories(dir.resolve("data"));
        Files.write(data.resolve("a"), new byte[1]);
        var scans = new Scans(dir.resolve("store"));
        for (var i = 0; i < 3; i++) { scans.scan(data, null); Thread.sleep(1100); }
        assertEquals(2, scans.all().size());
        assertTrue(scans.covering(data.resolve("sub")).isPresent());
    }
}
