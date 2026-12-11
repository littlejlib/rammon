package littlejlib.rammon.guest;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GuestParseTest {

    @Test void wslList() {
        var d = Wsl.list(" \0 NAME   STATE   VERSION\n* Ubuntu            Stopped         2\n  chromium-build    Running         2\n");
        assertEquals(2, d.size());
        assertEquals("Ubuntu", d.get(0).name());
        assertTrue(d.get(0).isDefault());
        assertEquals("Running", d.get(1).state());
    }

    @Test void wslConfigKeepsCapsAndDefaults() throws Exception {
        var f = Files.createTempFile("wslconfig", "");
        Files.writeString(f, "[wsl2]\nmemory=10GB\nswap=32GB\nswapFile=D:\\\\wsl\\\\swap.vhdx\n[other]\nprocessors=2\n");
        var c = Wsl.config(f);
        assertEquals("memory cap 10GB", c.get(0));
        assertTrue(c.get(1).startsWith("swap 32GB in D:\\wsl"));
        assertTrue(c.get(2).contains("default"));
    }

    @Test void linuxFreeAndPressure() {
        var m = Parse.free("              total        used        free      shared  buff/cache   available\nMem:     8000000000  2000000000  1000000000     1000000  5000000000  5500000000\nSwap:    4000000000   100000000  3900000000\n");
        assertEquals(8000000000L, m.total());
        assertEquals(2500000000L, m.used());
        assertEquals(5000000000L, m.cache());
        assertEquals(100000000L, m.swapUsed());
        assertTrue(Parse.linuxPressure("some avg10=12.50 avg60=1.00 avg300=0.00 total=1\nfull avg10=3.00 avg60=0.00 avg300=0.00 total=1\n").startsWith("high"));
        assertEquals("", Parse.linuxPressure(""));
        assertEquals("0.50 0.40 0.30", Parse.load("0.50 0.40 0.30 1/200 999\n"));
    }

    @Test void linuxTopRows() {
        var rows = Parse.linuxTop("top - 10:00:00 up 1 day\nTasks: 3 total\n\n    PID USER      PR  NI    VIRT    RES S  %CPU  %MEM     TIME+ COMMAND\n   10 root      20   0   10000   2048 R  55.0   0.1   0:01.00 node\n   11 root      20   0   10000    512m S  10,5   0.1   0:01.00 my daemon\n", 3);
        assertEquals(2, rows.size());
        assertEquals("node", rows.get(0).name());
        assertEquals(55.0, rows.get(0).cpu());
        assertEquals(2048L * 1024, rows.get(0).rss());
        assertEquals("my daemon", rows.get(1).name());
        assertEquals(10.5, rows.get(1).cpu());
        assertEquals(512L * 1048576, rows.get(1).rss());
    }

    static final String VM_STAT = "Mach Virtual Memory Statistics: (page size of 16384 bytes)\nPages free:                               1000.\nPages active:                            50000.\nPages inactive:                          20000.\nPages speculative:                         500.\nPages purgeable:                           100.\nFile-backed pages:                       10000.\nPages occupied by compressor:             2000.\n";

    @Test void macVmStat() {
        var m = Parse.vmStat(VM_STAT, 4294967296L, "total = 1024.00M  used = 512.50M  free = 511.50M  (encrypted)");
        assertEquals(1500L * 16384, m.free());
        assertEquals(10100L * 16384, m.cache());
        assertEquals(2000L * 16384, m.compressed());
        assertEquals(4294967296L - 1500L * 16384 - 10100L * 16384, m.used());
        assertEquals(1073741824L, m.swapTotal());
        assertEquals(Math.round(512.5 * 1048576), m.swapUsed());
    }

    @Test void macPressureAndTop() {
        assertEquals("warning (31% of memory free)", Parse.macPressure("2\n", "The system has 4294967296 (262144 pages with a page size of 16384).\nSystem-wide memory free percentage: 31%\n"));
        assertEquals("1.50 2.00 3.00", Parse.load("{ 1.50 2.00 3.00 }"));
        var top = Parse.macTop("PID    COMMAND      %CPU MEM\n1 first 99.0 1M\n\nPID    COMMAND      %CPU MEM\n312 WindowServer  42.5 410M+\n99 Google Chrome H 10.0 1G\n5 kernel_task 0.0 200M\n", 2);
        assertEquals(2, top.size());
        assertEquals("WindowServer", top.get(0).name());
        assertEquals(42.5, top.get(0).cpu());
        assertEquals("Google Chrome H", top.get(1).name());
        assertEquals(1073741824L, top.get(1).rss());
    }

    @Test void androidMeminfo() {
        var m = Parse.dumpsysMeminfo("Total RAM: 3,854,848K (status normal)\n Free RAM: 1,200,000K (  400,000K cached pss + 100K cached kernel + 0K free)\n Used RAM: 2,000,000K\n");
        assertEquals(3854848L * 1024, m.total());
        assertEquals(2000000L * 1024, m.used());
        assertEquals(400000L * 1024, m.cache());
    }

    @Test void stoppedGuestShowsLastKnownWithItsAge() throws Exception {
        var dir = Files.createTempDirectory("guests");
        var running = new Guest("wsm", "macOS, WSM", "running", List.of(), new Guest.Mem(4L << 30, 2L << 30, 1L << 30, 1L << 30, -1, -1, -1), "normal", "1.00 1.00 1.00", List.of(), Guest.Host.NONE, "");
        var then = Instant.parse("2026-12-11T10:00:00Z");
        Guests.remember(dir, running, then);
        var stopped = Guest.of("wsm", "macOS, WSM", "stopped", List.of(), "");
        var text = Guests.text(List.of(stopped), dir, then.plusSeconds(7200));
        assertTrue(text.contains("stopped"));
        assertTrue(text.contains("last known 2 h 0 min ago"), text);
        assertTrue(text.contains("memory   used 2.0 of 4.0 GB"), text);
        assertTrue(Guests.text(List.of(Guest.of("Ubuntu", "linux", "stopped", List.of(), "")), Files.createTempDirectory("g2"), then).contains("Ubuntu"));
    }
    @Test void wsmStatusFromItsApi() {
        var st = Wsm.status("{\"state\":\"waiting_for_guest\",\"working_set_mb\":480,\"uptime_ms\":65000,\"vcpus\":2,\"ram_mb\":4096,\"headless\":true}");
        assertTrue(st.isPresent());
        assertEquals(List.of("2 vCPUs", "RAM 4096 MB", "idle shutdown on"), Wsm.settings(st, true));
        assertEquals(List.of("idle shutdown off"), Wsm.settings(java.util.Optional.empty(), false));
        assertTrue(Wsm.status("not json").isEmpty());
    }
}
