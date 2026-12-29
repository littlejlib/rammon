package littlejlib.rammon.fx;

import javafx.scene.Node;
import javafx.scene.input.*;

import java.util.function.BiConsumer;

/// Lets the mouse drag one heading or line onto another of the same kind; everything this does the keys do too.
final class Drag {

    static void on(Node node, String kind, String id, BiConsumer<String, String> dropped) {
        node.setOnDragDetected(e -> {
            var content = new ClipboardContent();
            content.putString(kind + "\t" + id);
            node.startDragAndDrop(TransferMode.MOVE).setContent(content);
            e.consume();
        });
        node.setOnDragOver(e -> {
            if (e.getDragboard().hasString() && e.getDragboard().getString().startsWith(kind + "\t")) e.acceptTransferModes(TransferMode.MOVE);
            e.consume();
        });
        node.setOnDragDropped(e -> {
            var from = e.getDragboard().getString().substring(kind.length() + 1);
            e.setDropCompleted(true);
            e.consume();
            if (!from.equals(id)) dropped.accept(from, id);
        });
    }
}
