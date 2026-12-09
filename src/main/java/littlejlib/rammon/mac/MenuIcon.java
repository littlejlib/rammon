package littlejlib.rammon.mac;

import java.awt.*;
import java.awt.image.BufferedImage;

/// The 2-digit percent on a colour that follows macOS's own pressure level; readable on a light or dark menu bar.
final class MenuIcon {

    static final int SIZE = 44;

    static BufferedImage draw(int percent, int level, boolean unseen) {
        var image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        var g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(level >= 4 ? new Color(0xC62828) : level >= 2 ? new Color(0xB26A00) : new Color(0x2E7D32));
        g.fillRoundRect(1, 4, SIZE - 2, SIZE - 8, 12, 12);
        g.setColor(Color.WHITE);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 28));
        var text = Integer.toString(Math.min(percent, 99));
        var m = g.getFontMetrics();
        g.drawString(text, (SIZE - m.stringWidth(text)) / 2, (SIZE - m.getHeight()) / 2 + m.getAscent());
        if (unseen) {
            g.setColor(new Color(0xFF9800));
            g.fillOval(SIZE - 14, 0, 14, 14);
        }
        g.dispose();
        return image;
    }
}
