package it.unibg.baton.ui;

import java.net.URL;

import it.unibg.baton.ui.controller.PersistenceController;
import it.unibg.baton.ui.controller.WorkflowController;
import it.unibg.baton.ui.model.EditorGraph;
import it.unibg.baton.ui.registry.BlockRegistry;
import it.unibg.baton.ui.view.AppIcon;
import it.unibg.baton.ui.view.HomeView;
import it.unibg.baton.ui.view.MainView;
import javafx.application.Application;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

public class BatonApp extends Application {

    private PersistenceController persistence;

    @Override
    public void start(Stage primaryStage) {
        EditorGraph graph = new EditorGraph();
        BlockRegistry registry = new BlockRegistry();
        this.persistence = new PersistenceController(registry.getCoreBlockFactory());
        WorkflowController controller = new WorkflowController(graph, persistence);

        // Si parte dalla home: l'editor si raggiunge solo aprendo un flow di un progetto
        StackPane root = new StackPane();
        MainView editor = new MainView(controller, persistence, registry);
        HomeView home = new HomeView(persistence, flow -> {
            Node previous = root.getChildren().getFirst();
            root.getChildren().setAll(editor);
            root.applyCss();
            root.layout();
            if (!editor.openFlowChart(flow)) {
                root.getChildren().setAll(previous);
            }
        });
        editor.setOnHome(() -> {
            home.showProject(persistence.getCurrentProject());
            root.getChildren().setAll(home);
        });
        root.getChildren().setAll(home);
        Scene scene = new Scene(root, 1280, 800);

        URL css = getClass().getResource("/styles/baton.css");
        if (css != null) {
            scene.getStylesheets().add(css.toExternalForm());
        }

        primaryStage.setTitle("Baton — Visual Workflow Editor");
        AppIcon.apply(primaryStage);
        primaryStage.setScene(scene);
        primaryStage.setOnCloseRequest(e -> {
            if (root.getChildren().contains(editor) && !editor.confirmLeave()) {
                e.consume();
            }
        });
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