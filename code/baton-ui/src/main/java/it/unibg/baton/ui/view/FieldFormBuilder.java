package it.unibg.baton.ui.view;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import it.unibg.baton.core.field.BooleanField;
import it.unibg.baton.core.field.Field;
import it.unibg.baton.core.field.NumericField;
import it.unibg.baton.core.field.Option;
import it.unibg.baton.core.field.SelectField;
import it.unibg.baton.core.field.TextField;
import it.unibg.baton.ui.model.EditorConnection;
import it.unibg.baton.ui.model.EditorGraph;
import it.unibg.baton.ui.model.EditorNode;
import it.unibg.baton.ui.model.PortHelper;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

public class FieldFormBuilder {

    private final EditorGraph graph;
    private final Runnable onGraphChanged;

    public FieldFormBuilder(EditorGraph graph, Runnable onGraphChanged) {
        this.graph = graph;
        this.onGraphChanged = onGraphChanged;
    }

    public VBox buildForm(EditorNode editorNode, List<Field<?>> fields, String keyPrefix) {
        VBox container = new VBox(10);

        for (Field<?> field : fields) {
            String fullKey = keyPrefix.isEmpty() ? field.getName() : keyPrefix + "." + field.getName();
            container.getChildren().add(buildFieldRow(editorNode, field, fullKey));
        }
        return container;
    }

    private VBox buildFieldRow(EditorNode editorNode, Field<?> field, String fullKey) {
        VBox row = new VBox(4);
        row.getStyleClass().add("form-field-box");

        // Intestazione campo: nome + * se obbligatorio + badge tipo
        HBox header = new HBox(6);
        header.setAlignment(Pos.CENTER_LEFT);

        Label nameLabel = new Label(field.getName() + (field.isRequired() ? " *" : ""));
        nameLabel.getStyleClass().add("field-label");

        Label typeBadge = new Label(PortHelper.typeLabel(field));
        typeBadge.getStyleClass().add("type-badge");
        typeBadge.setStyle("-fx-border-color: " + PortHelper.pinColorHex(field) + ";");

        header.getChildren().addAll(nameLabel, typeBadge);
        row.getChildren().add(header);

        if (field.getDescription() != null && !field.getDescription().isBlank()) {
            Label desc = new Label(field.getDescription());
            desc.getStyleClass().add("field-description");
            desc.setWrapText(true);
            row.getChildren().add(desc);
        }

        // Se il campo riceve dati da un altro blocco, mostra il collegamento invece del campo editabile
        Optional<EditorConnection> incoming = graph.findIncomingConnection(editorNode, fullKey);
        if (incoming.isPresent()) {
            EditorConnection conn = incoming.get();
            HBox linkedBox = new HBox(8);
            linkedBox.setAlignment(Pos.CENTER_LEFT);
            linkedBox.getStyleClass().add("linked-badge");

            Label linkText = new Label("← " + conn.fromNode().getCustomTitle() + " · " + conn.outKey());
            linkText.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(linkText, Priority.ALWAYS);

            Button unlinkBtn = new Button("Scollega");
            unlinkBtn.getStyleClass().add("small-danger-btn");
            unlinkBtn.setOnAction(e -> {
                graph.disconnect(conn);
                onGraphChanged.run();
            });

            linkedBox.getChildren().addAll(linkText, unlinkBtn);
            row.getChildren().add(linkedBox);
            return row;
        }

        // Altrimenti genera il controllo JavaFX adatto al tipo del Field (Java 21 sealed switch)
        Node control = switch (field) {
            case TextField tf    -> createTextControl(editorNode, tf, fullKey);
            case NumericField nf -> createNumericControl(editorNode, nf, fullKey);
            case BooleanField bf -> createBooleanControl(editorNode, bf, fullKey);
            case SelectField sf  -> createSelectControl(editorNode, sf, fullKey);
        };
        row.getChildren().add(control);
        return row;
    }

    private Node createTextControl(EditorNode node, TextField field, String fullKey) {
        javafx.scene.control.TextField tf = new javafx.scene.control.TextField();
        Object current = node.getConstant(fullKey);
        if (current != null) {
            tf.setText(String.valueOf(current));
        }
        tf.setPromptText(field.isRequired() ? "Inserisci testo..." : "Opzionale...");
        tf.textProperty().addListener((obs, oldV, newV) -> node.setConstant(fullKey, newV));
        return tf;
    }

    private Node createNumericControl(EditorNode node, NumericField field, String fullKey) {
        javafx.scene.control.TextField tf = new javafx.scene.control.TextField();
        Object current = node.getConstant(fullKey);
        if (current != null) {
            tf.setText(String.valueOf(current));
        }
        tf.setPromptText("Es. 42 o 3.14");
        tf.textProperty().addListener((obs, oldV, newV) -> {
            if (newV == null || newV.isBlank()) {
                node.removeConstant(fullKey);
                tf.setStyle("");
                return;
            }
            try {
                BigDecimal parsed = new BigDecimal(newV.trim());
                node.setConstant(fullKey, parsed);
                tf.setStyle("");
            } catch (NumberFormatException ex) {
                // Salva comunque la stringa grezza così la validazione core segnalerà l'errore esatto
                node.setConstant(fullKey, newV.trim());
                tf.setStyle("-fx-border-color: #ef4444;");
            }
        });
        return tf;
    }

    private Node createBooleanControl(EditorNode node, BooleanField field, String fullKey) {
        CheckBox cb = new CheckBox("Attivo (true)");
        Object current = node.getConstant(fullKey);
        boolean val = current instanceof Boolean b && b;
        cb.setSelected(val);
        if (field.isRequired() && current == null) {
            node.setConstant(fullKey, false);
        }
        cb.selectedProperty().addListener((obs, oldV, newV) -> node.setConstant(fullKey, newV));
        return cb;
    }

    private Node createSelectControl(EditorNode node, SelectField field, String fullKey) {
        VBox wrapper = new VBox(8);

        ComboBox<Option> combo = new ComboBox<>();
        combo.setMaxWidth(Double.MAX_VALUE);
        combo.getItems().addAll(field.getOptions());
        combo.setConverter(new StringConverter<>() {
            @Override
            public String toString(Option opt) {
                return opt == null ? "" : opt.name() + " — " + opt.description();
            }

            @Override
            public Option fromString(String s) {
                return null;
            }
        });

        VBox nestedContainer = new VBox(6);
        nestedContainer.setPadding(new Insets(0, 0, 0, 12));
        nestedContainer.getStyleClass().add("nested-fields-box");

        // Ripristina l'opzione selezionata (o seleziona la prima se obbligatoria)
        Object current = node.getConstant(fullKey);
        Option selected = field.getOptions().stream()
                .filter(o -> o.name().equals(current))
                .findFirst()
                .orElse(field.isRequired() ? field.getOptions().getFirst() : null);

        if (selected != null) {
            combo.setValue(selected);
            node.setConstant(fullKey, selected.name());
            renderNestedFields(node, fullKey, selected, nestedContainer);
        }

        combo.valueProperty().addListener((obs, oldOpt, newOpt) -> {
            node.removeConstantsWithPrefix(fullKey + ".");
            if (newOpt != null) {
                node.setConstant(fullKey, newOpt.name());
                combo.setTooltip(new Tooltip(newOpt.description()));
                renderNestedFields(node, fullKey, newOpt, nestedContainer);
            } else {
                node.removeConstant(fullKey);
                nestedContainer.getChildren().clear();
            }
        });

        wrapper.getChildren().addAll(combo, nestedContainer);
        return wrapper;
    }

    private void renderNestedFields(EditorNode node, String parentKey, Option opt, VBox target) {
        target.getChildren().clear();
        if (!opt.fields().isEmpty()) {
            target.getChildren().add(buildForm(node, opt.fields(), parentKey));
        }
    }
}
