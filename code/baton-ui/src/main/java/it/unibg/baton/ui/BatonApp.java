package it.unibg.baton.ui;

import java.net.URL;

import it.unibg.baton.ui.controller.WorkflowController;
import it.unibg.baton.ui.model.EditorGraph;
import it.unibg.baton.ui.registry.BlockRegistry;
import it.unibg.baton.ui.view.MainView;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class BatonApp extends Application {

    @Override
    public void start(Stage stage) {
        EditorGraph graph = new EditorGraph();
        WorkflowController controller = new WorkflowController(graph);
        BlockRegistry registry = new BlockRegistry();

        MainView root = new MainView(controller, registry);

        Scene scene = new Scene(root, 1280, 800);
        URL cssUrl = getClass().getResource("/styles/baton.css");
        if (cssUrl != null) {
            scene.getStylesheets().add(cssUrl.toExternalForm());
        }

        stage.setTitle("Baton — Workflow Editor");
        stage.setScene(scene);
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}