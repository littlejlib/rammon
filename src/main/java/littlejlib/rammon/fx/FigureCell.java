package littlejlib.rammon.fx;

import javafx.geometry.*;
import javafx.scene.control.TreeTableCell;
import javafx.scene.layout.*;

/// One figure of the list: white when nobody has more, with a thin bar under it in the column the list is sorted by, as on the taskbar card.
final class FigureCell extends TreeTableCell<ListRow, ListRow> {

    static final double SIDE = 6, THICK = 2.5, FROM_BOTTOM = 1.5, LEAST = 2;

    final int column;
    final boolean sorted;

    FigureCell(int column, boolean sorted) {
        this.column = column;
        this.sorted = sorted;
        setAlignment(Pos.CENTER_RIGHT);
        setPadding(new Insets(0, 7, 2, 0));
    }

    @Override protected void updateItem(ListRow row, boolean empty) {
        super.updateItem(row, empty);
        var shown = !empty && row != null;
        setText(shown ? row.text().get(column) : null);
        if (shown) {
            var most = row.most().get(column);
            setFont(Ink.font(13, most));
            setTextFill(most ? javafx.scene.paint.Color.WHITE : sorted ? Ink.TEXT : Ink.SOFT);
        }
        bar();
    }

    void bar() {
        var wide = sorted && !isEmpty() && getItem() != null ? (getWidth() - 2 * SIDE) * getItem().share() : 0;
        setBackground(wide < LEAST ? null : new Background(new BackgroundFill(Ink.BUSY, null, new Insets(getHeight() - THICK - FROM_BOTTOM, getWidth() - SIDE - wide, FROM_BOTTOM, SIDE))));
    }

    @Override protected void layoutChildren() {
        super.layoutChildren();
        bar();
    }
}
