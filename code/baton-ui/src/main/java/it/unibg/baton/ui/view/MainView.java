package it.unibg.baton.ui.view;

import java.util.List;

import java.util.Optional;

import it.unibg.baton.core.block.Block;
import it.unibg.baton.persistence.model.FlowChart;
import it.unibg.baton.persistence.model.Project;
import it.unibg.baton.ui.controller.PersistenceController;
import it.unibg.baton.ui.controller.WorkflowController;
import it.unibg.baton.ui.model.EditorNode;
import it.unibg.baton.ui.registry.BlockRegistry;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.Separator;
import javafx.scene.control.TextField;
import javafx.scene.control.ToolBar;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.control.Tooltip;
import javafx.util.StringConverter;

public class MainView extends BorderPane {

    private final WorkflowController controller;
    private final PersistenceController persistence;
    private final BlockRegistry registry;
    private final WorkflowCanvas canvas;
    private final BlockInspectorView inspector;
    private final Label activeDocLabel = new Label();
    private final Label toolbarStatusBadge = new Label("Pronto");
    private final Label statusLabel = new Label(
            "Pronto — Ctrl+S per salvare, rotella per zoom, tasto destro sullo sfondo per spostarti, Canc per eliminare");
    private int spawnOffset = 0;

    public MainView(WorkflowController controller, PersistenceController persistence, BlockRegistry registry) {
        this.controller = controller;
        this.persistence = persistence;
        this.registry = registry;

        this.canvas = new WorkflowCanvas(controller.getGraph());
        this.inspector = new BlockInspectorView(
                controller.getGraph(),
                canvas::rebuildAll,
                canvas::refreshAllNodes
        );

        canvas.setOnSelectionChanged(inspector::showNode);
        canvas.setOnGraphMutated(inspector::refresh);

        setTop(buildToolbar());
        setLeft(buildPalette());
        setCenter(canvas);
        setRight(inspector);
        setBottom(buildStatusBar());

        updateActiveDocLabel();

        // Scorciatoia Ctrl + S per salvare rapidamente
        KeyCombination saveShortcut = new KeyCodeCombination(KeyCode.S, KeyCombination.SHORTCUT_DOWN);
        setOnKeyPressed(e -> {
            if (saveShortcut.match(e)) {
                saveWorkflow();
                e.consume();
            }
        });
    }

    private ToolBar buildToolbar() {
    	
    	Button runBtn = new Button("▶ Esegui Workflow");
        runBtn.getStyleClass().add("run-btn");
        runBtn.setTooltip(new Tooltip("Attiva il Trigger manuale ed esegue il workflow"));
        runBtn.setOnAction(e -> runWorkflow(runBtn));
        
        Label brand = new Label("BATON");
        brand.getStyleClass().add("brand-title");

        Button projectsBtn = new Button("Progetti...");
        projectsBtn.getStyleClass().add("secondary-btn");
        projectsBtn.setOnAction(e -> openProjectManager());

        Button saveBtn = new Button("Salva");
        saveBtn.getStyleClass().add("secondary-btn");
        saveBtn.setOnAction(e -> saveWorkflow());

        Button saveAsBtn = new Button("Salva come...");
        saveAsBtn.getStyleClass().add("secondary-btn");
        saveAsBtn.setOnAction(e -> saveWorkflowAs());

        Button clearBtn = new Button("Nuovo / Pulisci");
        clearBtn.getStyleClass().add("secondary-btn");
        clearBtn.setOnAction(e -> {
            canvas.clearAll();
            persistence.detachActiveFlowChart();
            updateActiveDocLabel();
            spawnOffset = 0;
            setFeedback("Nuovo foglio di lavoro pronto", "neutral");
        });

        Button resetViewBtn = new Button("Centra Vista");
        resetViewBtn.getStyleClass().add("secondary-btn");
        resetViewBtn.setOnAction(e -> canvas.resetViewport());

        activeDocLabel.getStyleClass().add("active-doc-label");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        toolbarStatusBadge.getStyleClass().addAll("toolbar-status", "status-neutral");

        ToolBar bar = new ToolBar(
                brand, new Separator(),
                projectsBtn, saveBtn, saveAsBtn, new Separator(),
                runBtn, clearBtn, resetViewBtn, new Separator(),
                activeDocLabel, spacer, toolbarStatusBadge
        );
        bar.getStyleClass().add("top-toolbar");
        return bar;
    }

    private VBox buildPalette() {
        VBox palette = new VBox(8);
        palette.getStyleClass().add("palette-pane");
        palette.setPrefWidth(215);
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

    private void updateActiveDocLabel() {
        activeDocLabel.setText(persistence.getActiveDisplayName());
    }

    private void setFeedback(String message, String stateClass) {
        statusLabel.setText(message);
        toolbarStatusBadge.setText(message);
        toolbarStatusBadge.getStyleClass().removeAll("status-neutral", "status-running", "status-success", "status-error");
        toolbarStatusBadge.getStyleClass().add("status-" + stateClass);
    }

    private void spawnBlock(String displayName) {
        Block block = registry.create(displayName);
        double x = 60 + (spawnOffset % 5) * 45;
        double y = 60 + (spawnOffset % 5) * 35;
        spawnOffset++;

        EditorNode node = controller.getGraph().addNode(block, x, y);
        canvas.addBlockNode(node);
        setFeedback("Aggiunto: " + node.getCustomTitle(), "neutral");
    }

    private void openProjectManager() {
        ProjectManagerDialog dialog = new ProjectManagerDialog(persistence, getScene().getWindow());
        Optional<FlowChart> chosen = dialog.showAndWait();
        updateActiveDocLabel();

        chosen.ifPresent(fc -> {
            try {
                FlowChart loaded = persistence.loadFlowChart(fc.id(), controller.getGraph());
                canvas.loadFromGraph();
                inspector.showNode(null);
                updateActiveDocLabel();
                setFeedback("Aperto: " + loaded.name(), "success");
            } catch (RuntimeException ex) {
                setFeedback("Errore caricamento", "error");
                showError("Impossibile aprire il flow chart", ex.getMessage());
            }
        });
    }

    private void saveWorkflow() {
        if (!persistence.hasActiveFlowChart()) {
            saveWorkflowAs();
            return;
        }
        try {
            FlowChart saved = persistence.saveCurrentGraph(controller.getGraph());
            updateActiveDocLabel();
            setFeedback("Salvato: " + saved.name(), "success");
        } catch (RuntimeException ex) {
            setFeedback("Errore salvataggio", "error");
            showError("Impossibile salvare il flow chart", ex.getMessage());
        }
    }

    private void saveWorkflowAs() {
        try {
            List<Project> projects = persistence.listProjects();
            if (projects.isEmpty()) {
                // Crea automaticamente un progetto di default al primo salvataggio
                Project defaultProj = persistence.createProject("Progetto Predefinito", "Creato automaticamente");
                projects = List.of(defaultProj);
            }

            Dialog<SaveAsChoice> dlg = new Dialog<>();
            dlg.setTitle("Salva Flow Chart");
            dlg.setHeaderText("Scegli il progetto e il nome del flow chart");
            dlg.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

            ComboBox<Project> projectCombo = new ComboBox<>();
            projectCombo.getItems().addAll(projects);
            projectCombo.setMaxWidth(Double.MAX_VALUE);
            projectCombo.setConverter(new StringConverter<>() {
                @Override public String toString(Project p) { return p == null ? "" : p.name(); }
                @Override public Project fromString(String s) { return null; }
            });
            Project activeProj = persistence.getCurrentProject();
            projectCombo.setValue(activeProj != null ? activeProj : projects.getFirst());

            TextField nameField = new TextField(
                    persistence.hasActiveFlowChart() ? persistence.getCurrentFlowChart().name() + " (copia)" : "Nuovo Workflow");

            GridPane grid = new GridPane();
            grid.setHgap(10);
            grid.setVgap(8);
            grid.setPadding(new Insets(10));
            grid.add(new Label("Progetto:"), 0, 0);
            grid.add(projectCombo, 1, 0);
            grid.add(new Label("Nome Flow Chart:"), 0, 1);
            grid.add(nameField, 1, 1);
            dlg.getDialogPane().setContent(grid);

            dlg.setResultConverter(btn -> btn == ButtonType.OK && projectCombo.getValue() != null
                    ? new SaveAsChoice(projectCombo.getValue(), nameField.getText())
                    : null);

            dlg.showAndWait().ifPresent(choice -> {
                try {
                    FlowChart saved = persistence.saveGraphAs(choice.project().id(), choice.name(), controller.getGraph());
                    updateActiveDocLabel();
                    setFeedback("Salvato come: " + saved.name(), "success");
                } catch (RuntimeException ex) {
                    setFeedback("Errore salvataggio", "error");
                    showError("Impossibile salvare il flow chart", ex.getMessage());
                }
            });
        } catch (RuntimeException ex) {
            showError("Errore database", ex.getMessage());
        }
    }

    private record SaveAsChoice(Project project, String name) {}

    private void runWorkflow(Button runBtn) {
        if (!controller.hasManualTrigger()) {
            setFeedback("Trigger manuale mancante", "error");
            showWarning(
                    "Trigger manuale mancante",
                    "Il workflow non può partire senza un blocco Trigger manuale.\n"
                            + "Aggiungi un Trigger dalla palette a sinistra e collegalo ai blocchi da eseguire."
            );
            return;
        }

        if (!controller.hasConnectedManualTrigger()) {
            setFeedback("Trigger manuale non collegato", "error");
            showWarning(
                    "Trigger manuale non collegato",
                    "Il Trigger manuale è presente ma non è collegato a nessun blocco.\n"
                            + "Collega l'uscita start del Trigger al primo blocco da eseguire."
            );
            return;
        }

        runBtn.setDisable(true);
        setFeedback("Esecuzione in corso...", "running");
        canvas.refreshAllNodes();

        String wfName = persistence.hasActiveFlowChart()
                ? persistence.getCurrentFlowChart().name()
                : "Baton Workflow";

        controller.executeAsync(wfName, result -> {
            runBtn.setDisable(false);
            canvas.refreshAllNodes();
            inspector.refresh();

            if (result.success()) {
                setFeedback(result.message(), "success");
            } else {
                setFeedback("Errore: " + result.message(), "error");
                showError("Il workflow si è interrotto", result.message());
            }
        });
    }

    private void showWarning(String header, String message) {
        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.setTitle("Avviso");
        alert.setHeaderText(header);
        alert.setContentText(message);
        alert.showAndWait();
    }

    private void showError(String header, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Errore");
        alert.setHeaderText(header);
        alert.setContentText(message);
        alert.showAndWait();
    }
}