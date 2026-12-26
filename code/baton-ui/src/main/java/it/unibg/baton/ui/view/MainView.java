package it.unibg.baton.ui.view;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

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
import javafx.scene.control.ButtonBar;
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

/** Editor di un singolo flow. Il flow appartiene sempre a un progetto e si apre dalla {@link HomeView}. */
public class MainView extends BorderPane {

    private final WorkflowController controller;
    private final PersistenceController persistence;
    private final BlockRegistry registry;
    private final WorkflowCanvas canvas;
    private final BlockInspectorView inspector;
    private final Button homeBtn = new Button();
    private final Label activeDocLabel = new Label();
    private Runnable onHome = () -> {};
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

        // Scorciatoia Ctrl + S per salvare rapidamente
        KeyCombination saveShortcut = new KeyCodeCombination(KeyCode.S, KeyCombination.SHORTCUT_DOWN);
        setOnKeyPressed(e -> {
            if (saveShortcut.match(e)) {
                saveWorkflow();
                e.consume();
            }
        });
    }

    public void setOnHome(Runnable listener) {
        this.onHome = listener;
    }

    /**
     * Carica un flow nell'editor. La vista deve essere già nella scena.
     *
     * @return {@code false} se il caricamento non è riuscito
     */
    public boolean openFlowChart(FlowChart flowChart) {
        try {
            FlowChart loaded = persistence.loadFlowChart(flowChart.id(), controller.getGraph());
            canvas.loadFromGraph();
            persistence.markSaved(controller.getGraph());
            spawnOffset = 0;
            updateActiveDocLabel();
            setFeedback("Aperto: " + loaded.name(), "neutral");
            canvas.requestFocus();
            return true;
        } catch (RuntimeException ex) {
            showError("Impossibile aprire il flow", ex.getMessage());
            return false;
        }
    }

    /**
     * Se ci sono modifiche non salvate chiede se salvarle.
     *
     * @return {@code true} se si può lasciare l'editor
     */
    public boolean confirmLeave() {
        if (!persistence.hasUnsavedChanges(controller.getGraph())) {
            return true;
        }
        ButtonType save = new ButtonType("Salva", ButtonBar.ButtonData.YES);
        // Non ButtonData.NO: JavaFX lo collega a Esc, che deve invece annullare
        ButtonType discard = new ButtonType("Non salvare", ButtonBar.ButtonData.LEFT);
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION,
                "Se non salvi, le ultime modifiche andranno perse.", save, discard, ButtonType.CANCEL);
        alert.setTitle("Modifiche non salvate");
        alert.setHeaderText("Salvare le modifiche a \"" + persistence.getCurrentFlowChart().name() + "\"?");
        DialogTheme.apply(alert);

        ButtonType choice = alert.showAndWait().orElse(ButtonType.CANCEL);
        if (choice == save) {
            return saveWorkflow();
        }
        return choice == discard;
    }

    private void clearCanvas() {
        if (controller.getGraph().getNodes().isEmpty()) {
            return;
        }
        ButtonType clear = new ButtonType("Svuota", ButtonBar.ButtonData.OK_DONE);
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION,
                "Verranno rimossi tutti i blocchi e i collegamenti dal foglio.", clear, ButtonType.CANCEL);
        alert.setTitle("Svuota flow");
        alert.setHeaderText("Svuotare il flow?");
        DialogTheme.apply(alert);
        alert.getDialogPane().getStyleClass().add("danger-dialog");
        if (alert.showAndWait().filter(clear::equals).isPresent()) {
            canvas.clearAll();
            spawnOffset = 0;
            setFeedback("Flow svuotato, non ancora salvato", "neutral");
        }
    }

    private ToolBar buildToolbar() {
    	
    	Button runBtn = new Button("▶ Esegui Workflow");
        runBtn.getStyleClass().add("run-btn");
        runBtn.setTooltip(new Tooltip("Attiva il Trigger manuale ed esegue il workflow"));
        runBtn.setOnAction(e -> runWorkflow(runBtn));
        
        Label brand = new Label("Baton");
        brand.getStyleClass().add("brand-title");

        homeBtn.getStyleClass().add("back-btn");
        homeBtn.setTooltip(new Tooltip("Torna ai flow del progetto"));
        homeBtn.setOnAction(e -> {
            if (confirmLeave()) {
                onHome.run();
            }
        });

        Button saveBtn = new Button("Salva");
        saveBtn.getStyleClass().add("secondary-btn");
        saveBtn.setOnAction(e -> saveWorkflow());

        Button saveAsBtn = new Button("Salva come...");
        saveAsBtn.getStyleClass().add("secondary-btn");
        saveAsBtn.setOnAction(e -> saveWorkflowAs());

        Button clearBtn = new Button("Svuota");
        clearBtn.getStyleClass().add("secondary-btn");
        clearBtn.setOnAction(e -> clearCanvas());

        Button resetViewBtn = new Button("Centra Vista");
        resetViewBtn.getStyleClass().add("secondary-btn");
        resetViewBtn.setOnAction(e -> canvas.resetViewport());

        activeDocLabel.getStyleClass().add("active-doc-label");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        toolbarStatusBadge.getStyleClass().addAll("toolbar-status", "status-neutral");

        ToolBar bar = new ToolBar(
                brand, new Separator(),
                homeBtn, activeDocLabel, new Separator(),
                saveBtn, saveAsBtn, clearBtn, resetViewBtn,
                spacer, toolbarStatusBadge, runBtn
        );
        bar.getStyleClass().add("top-toolbar");
        return bar;
    }

    private VBox buildPalette() {
        VBox palette = new VBox(8);
        palette.getStyleClass().add("palette-pane");
        palette.setPrefWidth(215);
        palette.setPadding(new Insets(14));

        Label title = new Label("Blocchi");
        title.getStyleClass().add("section-title");
        palette.getChildren().add(title);

        Label hint = new Label("Clicca per aggiungere alla griglia:");
        hint.getStyleClass().add("muted-label");
        hint.setWrapText(true);
        palette.getChildren().add(hint);

        for (BlockRegistry.BlockEntry entry : registry.getAll().values()) {
            Button btn = new Button(entry.displayName());
            Region icon = new Region();
            icon.getStyleClass().addAll("block-icon", "icon-" + entry.factory().get().getClass().getSimpleName());
            btn.setGraphic(icon);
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
        homeBtn.setText("‹ " + persistence.getCurrentProject().name());
        activeDocLabel.setText(persistence.getCurrentFlowChart().name());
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

    private boolean saveWorkflow() {
        try {
            FlowChart saved = persistence.saveCurrentGraph(controller.getGraph());
            updateActiveDocLabel();
            setFeedback("Salvato: " + saved.name(), "success");
            return true;
        } catch (RuntimeException ex) {
            setFeedback("Errore salvataggio", "error");
            showError("Impossibile salvare il flow", ex.getMessage());
            return false;
        }
    }

    private void saveWorkflowAs() {
        try {
            List<Project> projects = persistence.listProjects();

            Dialog<SaveAsChoice> dlg = new Dialog<>();
            dlg.setTitle("Salva come");
            dlg.setHeaderText("Salva una copia del flow");
            dlg.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

            ComboBox<Project> projectCombo = new ComboBox<>();
            projectCombo.getItems().addAll(projects);
            projectCombo.setMaxWidth(Double.MAX_VALUE);
            projectCombo.setConverter(new StringConverter<>() {
                @Override public String toString(Project p) { return p == null ? "" : p.name(); }
                @Override public Project fromString(String s) { return null; }
            });
            projectCombo.setValue(persistence.getCurrentProject());

            TextField nameField = new TextField(persistence.getCurrentFlowChart().name() + " (copia)");

            GridPane grid = new GridPane();
            grid.setHgap(10);
            grid.setVgap(8);
            grid.setPadding(new Insets(10));
            grid.add(new Label("Progetto"), 0, 0);
            grid.add(projectCombo, 1, 0);
            grid.add(new Label("Nome"), 0, 1);
            grid.add(nameField, 1, 1);
            dlg.getDialogPane().setContent(grid);

            dlg.setResultConverter(btn -> btn == ButtonType.OK && projectCombo.getValue() != null
                    ? new SaveAsChoice(projectCombo.getValue(), nameField.getText())
                    : null);

            DialogTheme.apply(dlg);
            dlg.showAndWait().ifPresent(choice -> {
                try {
                    FlowChart saved = persistence.saveGraphAs(choice.project().id(), choice.name(), controller.getGraph());
                    updateActiveDocLabel();
                    setFeedback("Salvato come: " + saved.name(), "success");
                } catch (RuntimeException ex) {
                    setFeedback("Errore salvataggio", "error");
                    showError("Impossibile salvare il flow", ex.getMessage());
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

        List<EditorNode> triggers = controller.getConnectedTriggers();
        if (triggers.isEmpty()) {
            setFeedback("Trigger manuale non collegato", "error");
            showWarning(
                    "Trigger manuale non collegato",
                    "Il Trigger manuale è presente ma non è collegato a nessun blocco.\n"
                            + "Collega l'uscita start del Trigger al primo blocco da eseguire."
            );
            return;
        }

        Optional<EditorNode> start = triggers.size() == 1
                ? Optional.of(triggers.get(0))
                : chooseTrigger(triggers);
        if (start.isEmpty()) {
            return;
        }

        runBtn.setDisable(true);
        homeBtn.setDisable(true);
        setFeedback("Esecuzione in corso...", "running");
        canvas.refreshAllNodes();

        controller.executeAsync(start.get(), result -> {
            runBtn.setDisable(false);
            homeBtn.setDisable(false);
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

    private Optional<EditorNode> chooseTrigger(List<EditorNode> triggers) {
        ButtonType run = new ButtonType("Esegui", ButtonBar.ButtonData.OK_DONE);

        Dialog<EditorNode> dlg = new Dialog<>();
        dlg.setTitle("Esegui workflow");
        dlg.setHeaderText("Da quale trigger vuoi partire?");
        dlg.getDialogPane().getButtonTypes().addAll(run, ButtonType.CANCEL);

        ComboBox<EditorNode> triggerCombo = new ComboBox<>();
        triggerCombo.getItems().addAll(triggers);
        triggerCombo.setMaxWidth(Double.MAX_VALUE);
        triggerCombo.setConverter(new StringConverter<>() {
            @Override public String toString(EditorNode n) { return n == null ? "" : describeTrigger(n); }
            @Override public EditorNode fromString(String s) { return null; }
        });
        triggerCombo.setValue(triggers.get(0));
        dlg.getDialogPane().setContent(triggerCombo);

        dlg.setResultConverter(btn -> btn == run ? triggerCombo.getValue() : null);
        DialogTheme.apply(dlg);
        return dlg.showAndWait();
    }

    // I trigger hanno spesso lo stesso titolo: li distinguono i blocchi che avviano
    private String describeTrigger(EditorNode trigger) {
        String targets = controller.getGraph().getConnections().stream()
                .filter(conn -> conn.fromNode().equals(trigger))
                .map(conn -> conn.toNode().getCustomTitle())
                .distinct()
                .collect(Collectors.joining(", "));
        return trigger.getCustomTitle() + " → " + targets;
    }

    private void showWarning(String header, String message) {
        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.setTitle("Avviso");
        alert.setHeaderText(header);
        alert.setContentText(message);
        DialogTheme.apply(alert);
        alert.showAndWait();
    }

    private void showError(String header, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Errore");
        alert.setHeaderText(header);
        alert.setContentText(message);
        DialogTheme.apply(alert);
        alert.showAndWait();
    }
}