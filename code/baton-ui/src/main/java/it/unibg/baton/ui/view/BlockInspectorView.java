package it.unibg.baton.ui.view;

import java.util.List;
import java.util.Map;

import it.unibg.baton.core.block.Block;
import it.unibg.baton.core.field.Field;
import it.unibg.baton.ui.model.EditorConnection;
import it.unibg.baton.ui.model.EditorGraph;
import it.unibg.baton.ui.model.EditorNode;
import it.unibg.baton.ui.model.PortHelper;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

public class BlockInspectorView extends ScrollPane {

    private final EditorGraph graph;
    private final VBox content = new VBox(12);
    private final FieldFormBuilder formBuilder;
    private final Runnable onGraphChanged;
    private final Runnable onTitleChanged;
    private EditorNode currentNode;

    public BlockInspectorView(EditorGraph graph, Runnable onGraphChanged, Runnable onTitleChanged) {
        this.graph = graph;
        this.onGraphChanged = onGraphChanged;
        this.formBuilder = new FieldFormBuilder(graph, () -> {
            onGraphChanged.run();
            refresh();
        });
        this.onTitleChanged = onTitleChanged;

        getStyleClass().add("inspector-pane");
        setFitToWidth(true);
        setPrefWidth(320);

        content.setPadding(new Insets(14));
        setContent(content);

        showNode(null);
    }

    public void showNode(EditorNode node) {
        this.currentNode = node;
        refresh();
    }

    public void refresh() {
        content.getChildren().clear();

        if (currentNode == null) {
            Label empty = new Label("Seleziona un blocco sulla griglia per configurarne gli ingressi o vedere gli output.");
            empty.getStyleClass().add("muted-label");
            empty.setWrapText(true);
            content.getChildren().add(empty);
            return;
        }

        Block block = currentNode.getBlock();

        // Titolo personalizzabile (RF-01)
        Label sectionInfo = new Label("Blocco");
        sectionInfo.getStyleClass().add("section-title");

        TextField nameInput = new TextField(currentNode.getCustomTitle());
        nameInput.textProperty().addListener((obs, oldV, newV) -> {
            currentNode.setCustomTitle(newV);
            onTitleChanged.run();
        });

        Label desc = new Label(block.getDescription());
        desc.getStyleClass().add("field-description");
        desc.setWrapText(true);

        content.getChildren().addAll(sectionInfo, nameInput, desc, new Separator());

        // Sezione Attivatori collegati a questo blocco
        List<EditorConnection> activators = graph.findIncomingActivators(currentNode);
        if (!activators.isEmpty()) {
            Label sectionAct = new Label("Attivatori");
            sectionAct.getStyleClass().add("section-title");
            content.getChildren().add(sectionAct);

            for (EditorConnection act : activators) {
                HBox actRow = new HBox(8);
                actRow.setAlignment(Pos.CENTER_LEFT);
                actRow.getStyleClass().add("activator-linked-badge");

                Label actLabel = new Label("▶ " + act.fromNode().getCustomTitle() + " · " + act.outKey());
                actLabel.setMaxWidth(Double.MAX_VALUE);
                HBox.setHgrow(actLabel, Priority.ALWAYS);

                Button unlinkBtn = new Button("Scollega");
                unlinkBtn.getStyleClass().add("small-danger-btn");
                unlinkBtn.setOnAction(e -> {
                    graph.disconnect(act);
                    onGraphChanged.run();
                    refresh();
                });

                actRow.getChildren().addAll(actLabel, unlinkBtn);
                content.getChildren().add(actRow);
            }
            content.getChildren().add(new Separator());
        }

        // Sezione Input
        Label sectionIn = new Label("Input");
        sectionIn.getStyleClass().add("section-title");
        content.getChildren().add(sectionIn);

        List<Field<?>> inputFields = PortHelper.topLevelFields(block.getInputPort());
        if (inputFields.isEmpty()) {
            Label noIn = new Label("Questo blocco non richiede input.");
            noIn.getStyleClass().add("muted-label");
            content.getChildren().add(noIn);
        } else {
            content.getChildren().add(formBuilder.buildForm(currentNode, inputFields, ""));
        }

        content.getChildren().add(new Separator());

        // Sezione Output
        Label sectionOut = new Label("Output");
        sectionOut.getStyleClass().add("section-title");
        content.getChildren().add(sectionOut);

        List<Field<?>> outputFields = PortHelper.topLevelFields(block.getOutputPort());
        Map<String, Object> lastOutputs = currentNode.getLastOutputs();

        if (outputFields.isEmpty()) {
            Label noOut = new Label("Questo blocco non produce output.");
            noOut.getStyleClass().add("muted-label");
            content.getChildren().add(noOut);
        } else {
            for (Field<?> outField : outputFields) {
                VBox outBox = new VBox(2);
                outBox.getStyleClass().add("output-row");

                Label keyLbl = new Label(outField.getName() + " (" + PortHelper.typeLabel(outField) + ")");
                keyLbl.getStyleClass().add("field-label");

                Object val = lastOutputs.get(outField.getName());
                String text;
                String styleClass;
                if (val != null) {
                    text = "Valore: " + val;
                    styleClass = "output-value";
                } else if (currentNode.getStatus() == EditorNode.Status.SKIPPED) {
                    text = "Saltato (ramo non attivato)";
                    styleClass = "muted-label";
                } else if (currentNode.getStatus() == EditorNode.Status.SUCCESS) {
                    text = "Nessun valore prodotto";
                    styleClass = "muted-label";
                } else {
                    text = "Non ancora eseguito";
                    styleClass = "muted-label";
                }

                Label valLbl = new Label(text);
                valLbl.getStyleClass().add(styleClass);
                valLbl.setWrapText(true);

                outBox.getChildren().addAll(keyLbl, valLbl);
                content.getChildren().add(outBox);
            }
        }

        if (currentNode.getLastError() != null) {
            Label errLbl = new Label("Errore: " + currentNode.getLastError());
            errLbl.getStyleClass().add("error-box");
            errLbl.setWrapText(true);
            content.getChildren().add(errLbl);
        }
    }
}