package littlejlib.rammon.card;

import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.*;
import littlejlib.rammon.MemoryStats;
import littlejlib.rammon.journal.*;

import java.util.*;

import static littlejlib.rammon.card.Level.*;

/// The card in words: short bullets under bold headings, the figure of each line in the colour it has on the card.
final class CardDetails {

    static final double GB = 1L << 30, SIZE = 14;

    static Region of(MemoryStats ram, Vitals v) {
        var s = v.sensors();
        var t = s.thermal();
        var room = Headroom.of(ram, s);
        var box = new VBox(3);
        box.getChildren().add(line(bold("Processor work: "), answer(room.cpuWork()), plain("      "), bold("Graphics work: "), answer(room.gpuWork())));
        if (!room.reasons().isEmpty()) {
            box.getChildren().add(heading("Why"));
            room.reasons().forEach(r -> box.getChildren().add(bullet(plain(Character.toUpperCase(r.charAt(0)) + r.substring(1)))));
        }
        box.getChildren().add(heading("In use"));
        box.getChildren().add(bullet(bold("RAM  "), figure(ram.percent() + "%", Level.of(ram.percent(), Headroom.RAM_CAREFUL, Headroom.RAM_NO)), plain(String.format(Locale.ROOT, ",  %.1f of %.1f GB free", ram.available() / GB, ram.total() / GB))));
        if (s.known()) box.getChildren().add(bullet(bold("Processor  "), figure(Math.round(s.cpu() / 10f) + "%", PLAIN),
            plain((t.fastestMhz() <= 0 ? "" : String.format(Locale.ROOT, ",  %.1f of %.1f GHz", t.fastestMhz() / 1000.0, s.maxMhz() / 1000.0))
                + (t.cpuMilliWatts() < 0 ? "" : String.format(Locale.ROOT, ",  %.0f W", t.cpuMilliWatts() / 1000.0)))));
        for (var a : v.graphics().adapters()) box.getChildren().add(bullet(bold(a.name() + "  "),
            figure(Math.round(v.graphics().adapterPercent().getOrDefault(a.luid(), 0.0)) + "%", PLAIN), plain(graphics(a, CardModel.builtIn(a, t)))));
        if (t.processorC() >= 0 || t.diskC() >= 0 || v.graphics().adapters().stream().anyMatch(a -> a.tempC() >= 0)) {
            box.getChildren().add(heading("Temperatures"));
            if (t.processorC() >= 0) box.getChildren().add(heat("Processor", t.processorC(), TooHot.CPU - Headroom.WARM, TooHot.CPU));
            for (var a : v.graphics().adapters()) if (a.tempC() >= 0) {
                var limit = CardModel.builtIn(a, t) ? TooHot.CPU : TooHot.GPU;
                box.getChildren().add(heat(a.name(), a.tempC(), limit - Headroom.WARM, limit));
            }
            if (t.diskC() >= 0) box.getChildren().add(heat("Hottest disk", t.diskC(), TooHot.DISK, TooHot.DISK + Headroom.DISK_BAND));
        }
        var busy = s.busy().stream().sorted(Comparator.comparingInt((AppLoad a) -> Math.max(a.cpu(), a.gpu())).reversed()).limit(4).toList();
        if (!busy.isEmpty()) {
            box.getChildren().add(heading("Busiest apps"));
            busy.forEach(a -> box.getChildren().add(bullet(bold(a.name() + "  "), plain("processor " + Math.round(a.cpu() / 10f) + "%" + (a.gpu() >= 10 ? ",  graphics " + Math.round(a.gpu() / 10f) + "%" : "")))));
        }
        box.setPadding(new Insets(12, 16, 14, 16));
        box.setBackground(new Background(new BackgroundFill(CardPainter.BACK, new CornerRadii(8), null)));
        box.setBorder(new Border(new BorderStroke(CardPainter.LINE, BorderStrokeStyle.SOLID, new CornerRadii(8), new BorderWidths(1))));
        return box;
    }

    static String graphics(GpuAdapter a, boolean builtIn) {
        var g = a.sensors();
        return (g.memoryFree() < 0 ? "" : String.format(Locale.ROOT, ",  %.1f of %.1f GB free", g.memoryFree() / GB, g.memoryTotal() / GB) + (builtIn ? ", then it borrows RAM" : ""))
            + (g.milliWatts() < 0 ? "" : String.format(Locale.ROOT, ",  %.0f W", g.milliWatts() / 1000.0)) + (g.slowedBy().isEmpty() ? "" : ",  slowed by " + g.slowedBy());
    }

    static Node heat(String name, int celsius, int careful, int tooHot) {
        return bullet(bold(name + "  "), figure(celsius + " °C", Level.of(celsius, careful, tooHot)), faint("   warm from " + careful + ", too hot from " + tooHot));
    }

    static Text answer(Headroom.Verdict v) {
        return switch (v) {
            case GO -> figure("go", FINE);
            case CAREFUL -> figure("careful", CAREFUL);
            case NO -> figure("no, not now", TOO_MUCH);
        };
    }

    static Node heading(String text) {
        var h = text(text, Color.web("#9FD3E8"), FontWeight.BOLD);
        VBox.setMargin(h, new Insets(8, 0, 0, 0));
        return h;
    }

    static TextFlow line(Text... parts) { return new TextFlow(parts); }

    static Node bullet(Text... parts) { return new HBox(text("  •  ", CardPainter.GRAY, FontWeight.BOLD), line(parts)); }

    static Text bold(String s) { return text(s, Color.WHITE, FontWeight.BOLD); }

    static Text plain(String s) { return text(s, Color.web("#E4E8EA"), FontWeight.NORMAL); }

    static Text faint(String s) { return text(s, CardPainter.GRAY, FontWeight.NORMAL); }

    static Text figure(String s, Level level) { return text(s, CardPainter.color(level), FontWeight.BOLD); }

    static Text text(String s, Color color, FontWeight weight) {
        var t = new Text(s);
        t.setFill(color);
        t.setFont(Font.font("Segoe UI", weight, SIZE));
        return t;
    }
}
