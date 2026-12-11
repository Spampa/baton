package it.unibg.baton.ui;

import java.net.URL;

import it.unibg.baton.ui.controller.PersistenceController;
import it.unibg.baton.ui.controller.WorkflowController;
import it.unibg.baton.ui.model.EditorGraph;
import it.unibg.baton.ui.registry.BlockRegistry;
import it.unibg.baton.ui.view.MainView;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class BatonApp extends Application {

    private PersistenceController persistence;

    @Override
    public void start(Stage primaryStage) {
        EditorGraph graph = new EditorGraph();
        BlockRegistry registry = new BlockRegistry();
        WorkflowController controller = new WorkflowController(graph);
        this.persistence = new PersistenceController(registry.getCoreBlockFactory());

        MainView root = new MainView(controller, persistence, registry);
        Scene scene = new Scene(root, 1280, 800);

        URL css = getClass().getResource("/styles/baton.css");
        if (css != null) {
            scene.getStylesheets().add(css.toExternalForm());
        }

        primaryStage.setTitle("Baton — Visual Workflow Editor");
        primaryStage.setScene(scene);
        primaryStage.show();
    }

    @Override
    public void stop() {
        if (persistence != null) {
            persistence.shutdown();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}