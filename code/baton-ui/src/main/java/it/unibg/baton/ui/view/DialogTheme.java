package it.unibg.baton.ui.view;

import java.net.URL;

import javafx.scene.control.Dialog;
import javafx.stage.Stage;

/** Applica alle finestre di dialogo lo stesso stile e la stessa icona della finestra principale. */
final class DialogTheme {

    private DialogTheme() {}

    static void apply(Dialog<?> dialog) {
        URL css = DialogTheme.class.getResource("/styles/baton.css");
        if (css != null) {
            dialog.getDialogPane().getStylesheets().add(css.toExternalForm());
        }
        dialog.getDialogPane().getStyleClass().add("manager-dialog");
        // Con una finestra padre le icone vengono già ereditate da JavaFX
        if (dialog.getOwner() == null && dialog.getDialogPane().getScene().getWindow() instanceof Stage stage) {
            AppIcon.apply(stage);
        }
    }
}
