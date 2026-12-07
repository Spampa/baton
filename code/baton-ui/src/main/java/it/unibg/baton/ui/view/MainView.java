package it.unibg.baton.ui.view;

import it.unibg.baton.core.block.Block;
import it.unibg.baton.ui.controller.WorkflowController;
import it.unibg.baton.ui.model.EditorNode;
import it.unibg.baton.ui.registry.BlockRegistry;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Separator;
import javafx.scene.control.ToolBar;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

public class MainView extends BorderPane {

    private final WorkflowController controller;
    private final BlockRegistry registry;
    private final WorkflowCanvas canvas;
    private final BlockInspectorView inspector;
    private final Label statusLabel = new Label("Pronto");
    private int spawnOffset = 0;

    public MainView(WorkflowController controller, BlockRegistry registry) {
        this.controller = controller;
        this.registry = registry;

        this.canvas = new WorkflowCanvas(controller.getGraph());
        this.inspector = new BlockInspectorView(
                controller.getGraph(),
                canvas::rebuildWires,
                canvas::refreshAllNodes
        );

        canvas.setOnSelectionChanged(inspector::showNode);
        canvas.setOnGraphMutated(inspector::refresh);

        setTop(buildToolbar());
        setLeft(buildPalette());
        setCenter(canvas);
        setRight(inspector);
        setBottom(buildStatusBar());
    }

    private ToolBar buildToolbar() {
        Label brand = new Label("BATON");
        brand.getStyleClass().add("brand-title");

        Button runBtn = new Button("▶ Esegui Workflow");
        runBtn.getStyleClass().add("run-btn");
        runBtn.setOnAction(e -> runWorkflow(runBtn));

        Button clearBtn = new Button("Pulisci");
        clearBtn.getStyleClass().add("secondary-btn");
        clearBtn.setOnAction(e -> {
            canvas.clearAll();
            spawnOffset = 0;
            statusLabel.setText("Canvas svuotata");
        });

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        ToolBar bar = new ToolBar(brand, new Separator(), runBtn, clearBtn, spacer);
        bar.getStyleClass().add("top-toolbar");
        return bar;
    }

    private VBox buildPalette() {
        VBox palette = new VBox(8);
        palette.getStyleClass().add("palette-pane");
        palette.setPrefWidth(210);
        palette.setPadding(new Insets(14));

        Label title = new Label("BLOCCHI DISPONIBILI");
        title.getStyleClass().add("section-title");
        palette.getChildren().add(title);

        Label hint = new Label("Clicca per aggiungere alla griglia:");
        hint.getStyleClass().add("muted-label");
        hint.setWrapText(true);
        palette.getChildren().add(hint);

        for (BlockRegistry.BlockEntry entry : registry.getAll().values()) {
            Button btn = new Button("+ " + entry.displayName());
            btn.getStyleClass().add("palette-btn");
            btn.setMaxWidth(Double.MAX_VALUE);
            btn.setOnAction(e -> spawnBlock(entry.displayName()));
            palette.getChildren().add(btn);
        }
        return palette;
    }

    private HBox buildStatusBar() {
        HBox bar = new HBox(statusLabel);
        bar.getStyleClass().add("status-bar");
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(6, 12, 6, 12));
        return bar;
    }

    private void spawnBlock(String displayName) {
        Block block = registry.create(displayName);
        double x = 60 + (spawnOffset % 5) * 45;
        double y = 60 + (spawnOffset % 5) * 35;
        spawnOffset++;

        EditorNode node = controller.getGraph().addNode(block, x, y);
        canvas.addBlockNode(node);
        statusLabel.setText("Aggiunto: " + node.getCustomTitle());
    }

    private void runWorkflow(Button runBtn) {
        runBtn.setDisable(true);
        statusLabel.setText("Esecuzione in corso...");
        canvas.refreshAllNodes();

        controller.executeAsync("Baton Workflow", result -> {
            runBtn.setDisable(false);
            canvas.refreshAllNodes();
            inspector.refresh();
            statusLabel.setText(result.message());

            if (!result.success()) {
                Alert alert = new Alert(Alert.AlertType.ERROR);
                alert.setTitle("Errore esecuzione");
                alert.setHeaderText("Il workflow si è interrotto");
                alert.setContentText(result.message());
                alert.showAndWait();
            }
        });
    }
}
