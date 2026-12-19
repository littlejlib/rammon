package littlejlib.rammon.fx;

import javafx.scene.control.*;

/// The name of an app, a process or a folder, and softer how many processes the app has.
final class NameCell extends TreeTableCell<ListRow, ListRow> {

    final Label count = new Label();

    NameCell() {
        setContentDisplay(ContentDisplay.RIGHT);
        setGraphicTextGap(4);
        count.setTextFill(Ink.DIM);
    }

    @Override protected void updateItem(ListRow row, boolean empty) {
        super.updateItem(row, empty);
        var shown = !empty && row != null;
        var counted = shown && row.pid() == 0 && !row.app().isEmpty() && row.label().startsWith(row.app() + " (");
        setText(!shown ? null : counted ? row.app() : row.label());
        if (counted) count.setText(row.label().substring(row.app().length() + 1));
        setGraphic(counted ? count : null);
        if (shown) setTextFill(row.process() ? Ink.SOFT : Ink.TEXT);
    }
}
