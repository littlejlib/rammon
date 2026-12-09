package littlejlib.rammon.fx;

import javafx.geometry.*;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.*;
import javafx.stage.*;

/// Small windows with F-keys for their buttons; Enter and letters never act.
final class Dialogs {

    static Stage open(Window owner, String title, String text, Button... buttons) {
        var stage = new Stage();
        stage.initOwner(owner);
        stage.initModality(Modality.WINDOW_MODAL);
        stage.setTitle("rammon");
        var head = new Label(title);
        head.getStyleClass().add("head");
        var body = new Label(text);
        body.setWrapText(true);
        for (var b : buttons) {
            b.setFocusTraversable(false);
            b.setMnemonicParsing(false);
        }
        var box = new VBox(12, head, body, new HBox(8, buttons));
        box.setPadding(new Insets(16));
        box.setPrefWidth(480);
        var scene = new Scene(box);
        scene.getStylesheets().add(MainWindow.CSS);
        scene.addEventFilter(KeyEvent.KEY_PRESSED, e -> { if (e.getCode() == KeyCode.ESCAPE) stage.close(); });
        stage.setScene(scene);
        return stage;
    }

    static void tell(Window owner, String title, String text) {
        var close = new Button("Esc Close");
        var stage = open(owner, title, text, close);
        close.setOnAction(e -> stage.close());
        stage.show();
    }

    static void confirm(Window owner, String title, String text, String verb, Runnable yes) {
        var go = new Button("F2 " + verb);
        var cancel = new Button("Esc Cancel");
        var stage = open(owner, title, text, go, cancel);
        Runnable run = () -> {
            stage.close();
            yes.run();
        };
        go.setOnAction(e -> run.run());
        cancel.setOnAction(e -> stage.close());
        stage.getScene().addEventFilter(KeyEvent.KEY_PRESSED, e -> { if (e.getCode() == KeyCode.F2) run.run(); });
        stage.show();
    }
}
