package it.unibg.baton.ui.view;

import java.net.URL;

import javafx.scene.image.Image;
import javafx.stage.Stage;

/** Icona dell'applicazione, in più dimensioni per barra del titolo e barra delle applicazioni. */
public final class AppIcon {

    private static final int[] SIZES = {16, 32, 48, 64, 128, 256};

    private AppIcon() {}

    public static void apply(Stage stage) {
        for (int size : SIZES) {
            URL icon = AppIcon.class.getResource("/icons/baton-" + size + ".png");
            if (icon != null) {
                stage.getIcons().add(new Image(icon.toExternalForm()));
            }
        }
    }
}
