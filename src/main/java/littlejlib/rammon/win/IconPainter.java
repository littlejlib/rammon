package littlejlib.rammon.win;

import littlejlib.rammon.Display;

import java.lang.foreign.*;

import static java.lang.foreign.ValueLayout.*;
import static littlejlib.rammon.win.Win32.*;

/// Draws the number with GDI in white on black, then uses that as coverage: the result is the
/// digits in the taskbar's text colour on a transparent icon, or white on red at 100%.
final class IconPainter {

    static final int DARK_TEXT = 0x000000, LIGHT_TEXT = 0xFFFFFF, FULL_BACK = 0xD13438, ALERT_DOT = 0xFF8C00, SIGN_BACK = 0x2E7D32;
    static final int CENTERED = 0x1 | 0x4 | 0x20 | 0x100, BOLD = 700, ANTIALIASED = 4;
    static final float FONT_HEIGHT = 1.0f, FONT_WIDTH = 0.46f;

    static int[] pixels(Display d, Style style) {
        var n = style.size();
        var coverage = coverage(d.number(), n);
        var out = new int[n * n];
        for (var i = 0; i < out.length; i++)
            out[i] = d.full() ? 0xFF000000 | blend(FULL_BACK, LIGHT_TEXT, coverage[i])
                : coverage[i] << 24 | (style.light() ? DARK_TEXT : LIGHT_TEXT);
        return out;
    }

    /// A white R on the green rounded square of the program icon; "RAM" itself cannot be read at 16 to 24 pixels.
    static int[] sign(int n) {
        var coverage = coverage("R", n, 0.95f, 0.6f);
        var out = new int[n * n];
        var r = n / 5.0;
        for (var y = 0; y < n; y++)
            for (var x = 0; x < n; x++) {
                var dx = Math.max(0, Math.max(r - x - 0.5, x + 0.5 - (n - r)));
                var dy = Math.max(0, Math.max(r - y - 0.5, y + 0.5 - (n - r)));
                var edge = (int) Math.round(255 * Math.clamp(r + 0.5 - Math.hypot(dx, dy), 0, 1));
                out[y * n + x] = edge << 24 | blend(SIGN_BACK, LIGHT_TEXT, coverage[y * n + x]);
            }
        return out;
    }

    /// An orange dot in the top right corner: an alert is waiting.
    static int[] dot(int[] argb, int n) {
        var r = Math.max(2, n / 6);
        for (var y = 0; y < 2 * r; y++)
            for (var x = n - 2 * r; x < n; x++) {
                double dx = x + 0.5 - (n - r), dy = y + 0.5 - r;
                if (dx * dx + dy * dy <= r * r) argb[y * n + x] = 0xFF000000 | ALERT_DOT;
            }
        return argb;
    }

    static int blend(int from, int to, int amount) {
        var result = 0;
        for (var shift = 0; shift <= 16; shift += 8) {
            var f = from >> shift & 0xFF;
            result |= f + ((to >> shift & 0xFF) - f) * amount / 255 << shift;
        }
        return result;
    }

    static int[] coverage(String text, int n) { return coverage(text, n, FONT_HEIGHT, FONT_WIDTH); }

    static int[] coverage(String text, int n, float tall, float wide) {
        try (var a = Arena.ofConfined()) {
            var dc = (MemorySegment) CreateCompatibleDC.invokeExact(NULL);
            var bitsOut = a.allocate(ADDRESS);
            var bitmap = dib(a, dc, n, bitsOut);
            var font = (MemorySegment) CreateFontW.invokeExact(-Math.round(n * tall), Math.round(n * wide), 0, 0, BOLD,
                0, 0, 0, 1, 0, 0, ANTIALIASED, 0, wide(a, "Segoe UI"));
            var oldBitmap = (MemorySegment) SelectObject.invokeExact(dc, bitmap);
            var oldFont = (MemorySegment) SelectObject.invokeExact(dc, font);
            var mode = (int) SetBkMode.invokeExact(dc, 1);
            var color = (int) SetTextColor.invokeExact(dc, 0xFFFFFF);
            var rect = a.allocateFrom(JAVA_INT, 0, 0, n, n);
            var height = (int) DrawTextW.invokeExact(dc, wide(a, text), -1, rect, CENTERED);
            var flushed = (int) GdiFlush.invokeExact();
            var pixels = bitsOut.get(ADDRESS, 0).reinterpret(n * n * 4L).toArray(JAVA_INT);
            for (var i = 0; i < pixels.length; i++) pixels[i] = pixels[i] >> 8 & 0xFF;
            var font0 = (MemorySegment) SelectObject.invokeExact(dc, oldFont);
            var bitmap0 = (MemorySegment) SelectObject.invokeExact(dc, oldBitmap);
            delete(font);
            delete(bitmap);
            var deleted = (int) DeleteDC.invokeExact(dc);
            return pixels;
        } catch (Throwable t) { throw fail(t); }
    }

    static void delete(MemorySegment object) throws Throwable {
        var deleted = (int) DeleteObject.invokeExact(object);
    }

    static MemorySegment dib(Arena a, MemorySegment dc, int n, MemorySegment bitsOut) throws Throwable {
        var bmi = a.allocate(40, 4);
        bmi.set(JAVA_INT, 0, 40);
        bmi.set(JAVA_INT, 4, n);
        bmi.set(JAVA_INT, 8, -n);
        bmi.set(JAVA_SHORT, 12, (short) 1);
        bmi.set(JAVA_SHORT, 14, (short) 32);
        var bitmap = (MemorySegment) CreateDIBSection.invokeExact(dc, bmi, 0, bitsOut, NULL, 0);
        if (bitmap.equals(NULL)) throw new IllegalStateException("CreateDIBSection failed");
        return bitmap;
    }

    /// An HICON of those pixels; the caller destroys it.
    static MemorySegment icon(Display d, Style style, boolean alert) {
        var n = style.size();
        var argb = alert ? dot(pixels(d, style), n) : pixels(d, style);
        try (var a = Arena.ofConfined()) {
            var bitsOut = a.allocate(ADDRESS);
            var color = dib(a, NULL, n, bitsOut);
            MemorySegment.copy(argb, 0, bitsOut.get(ADDRESS, 0).reinterpret(n * n * 4L), JAVA_INT, 0, argb.length);
            var mask = (MemorySegment) CreateBitmap.invokeExact(n, n, 1, 1, a.allocate((n + 15) / 16 * 2L * n));
            var info = a.allocate(32, 8);
            info.set(JAVA_INT, 0, 1);
            info.set(ADDRESS, 16, mask);
            info.set(ADDRESS, 24, color);
            var icon = (MemorySegment) CreateIconIndirect.invokeExact(info);
            delete(color);
            delete(mask);
            if (icon.equals(NULL)) throw new IllegalStateException("CreateIconIndirect failed");
            return icon;
        } catch (Throwable t) { throw fail(t); }
    }
}
