package it.unibg.baton.ui.view;

import java.util.List;
import it.unibg.baton.core.field.Option;
import it.unibg.baton.core.field.SelectField;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import it.unibg.baton.core.field.Field;
import it.unibg.baton.ui.model.EditorNode;
import it.unibg.baton.ui.model.PortHelper;
import javafx.geometry.Insets;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

public class BlockNodeView extends VBox {

    public interface InteractionListener {
        void onSelect(BlockNodeView nodeView);
        void onDelete(BlockNodeView nodeView);
        void onStartWire(BlockNodeView fromView, String outKey, Circle outPin, double sceneX, double sceneY);
        void onDragWire(double sceneX, double sceneY);
        void onEndWire(double sceneX, double sceneY);
    }

    private final EditorNode model;
    private final InteractionListener listener;
    private final HBox header = new HBox(8);
    private final Label titleLabel = new Label();
    private final Circle statusDot = new Circle(4);
    private final VBox inputsCol = new VBox(8);
    private final VBox outputsCol = new VBox(8);

    private final Map<String, Circle> inputPins = new LinkedHashMap<>();
    private final Map<String, Circle> outputPins = new LinkedHashMap<>();

    private double dragOffsetX;
    private double dragOffsetY;
    private boolean draggingCard;

    public BlockNodeView(EditorNode model, InteractionListener listener) {
        this.model = model;
        this.listener = listener;

        getStyleClass().add("block-node");
        setPrefWidth(255);
        setLayoutX(model.getX());
        setLayoutY(model.getY());

        // Header
        header.getStyleClass().add("block-header");
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(8, 10, 8, 10));

        titleLabel.setText(model.getCustomTitle());
        titleLabel.getStyleClass().add("block-title");
        titleLabel.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(titleLabel, Priority.ALWAYS);

        Button deleteBtn = new Button("×");
        deleteBtn.getStyleClass().add("node-delete-btn");
        deleteBtn.setOnAction(e -> {
            e.consume();
            listener.onDelete(this);
        });

        Region icon = new Region();
        icon.getStyleClass().addAll("block-icon", "icon-" + model.getBlock().getClass().getSimpleName());

        header.getChildren().addAll(icon, titleLabel, statusDot, deleteBtn);

        // Corpo con colonna input (sinistra) e colonna output (destra)
        HBox body = new HBox(12);
        body.setPadding(new Insets(10, 0, 10, 0));
        // I pin sporgono a cavallo del bordo della card
        inputsCol.setTranslateX(-7);
        outputsCol.setTranslateX(7);

        inputsCol.setAlignment(Pos.CENTER_LEFT);
        outputsCol.setAlignment(Pos.CENTER_RIGHT);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        body.getChildren().addAll(inputsCol, spacer, outputsCol);
        getChildren().addAll(header, body);

        rebuildPorts();

        // Drag dell'intera card in coordinate locali del layer genitore (compatibile con zoom/pan)
        setOnMousePressed(e -> {
            if (e.getButton() != MouseButton.PRIMARY) {
                return;
            }
            e.consume();
            listener.onSelect(this);
            toFront();
            if (getParent() != null) {
                Point2D local = getParent().sceneToLocal(e.getSceneX(), e.getSceneY());
                dragOffsetX = local.getX() - getLayoutX();
                dragOffsetY = local.getY() - getLayoutY();
                draggingCard = true;
            }
        });

        setOnMouseDragged(e -> {
            if (!draggingCard || getParent() == null) {
                return;
            }
            e.consume();
            Point2D local = getParent().sceneToLocal(e.getSceneX(), e.getSceneY());
            double nx = Math.max(0, local.getX() - dragOffsetX);
            double ny = Math.max(0, local.getY() - dragOffsetY);
            setLayoutX(nx);
            setLayoutY(ny);
            model.setX(nx);
            model.setY(ny);
        });

        setOnMouseReleased(e -> {
            if (draggingCard) {
                draggingCard = false;
                e.consume();
            }
        });

        refreshVisualState();
    }

    public final void rebuildPorts() {
        initRequiredSelectDefaults(PortHelper.topLevelFields(model.getBlock().getInputPort()), "");

        inputsCol.getChildren().clear();
        outputsCol.getChildren().clear();
        inputPins.clear();
        outputPins.clear();

        for (PortHelper.PortEntry entry : PortHelper.activeInputEntries(model)) {
            inputsCol.getChildren().add(createInputPinRow(entry.key(), entry.field()));
        }

        for (Field<?> f : PortHelper.topLevelFields(model.getBlock().getOutputPort())) {
            outputsCol.getChildren().add(createOutputPinRow(f));
        }
    }

    private void initRequiredSelectDefaults(List<Field<?>> fields, String keyPrefix) {
        for (Field<?> field : fields) {
            if (field instanceof SelectField sf) {
                String fullKey = keyPrefix.isEmpty() ? sf.getName() : keyPrefix + "." + sf.getName();
                Object current = model.getConstant(fullKey);
                Option selected = sf.getOptions().stream()
                        .filter(o -> o.name().equals(current))
                        .findFirst()
                        .orElse(sf.isRequired() && !sf.getOptions().isEmpty() ? sf.getOptions().getFirst() : null);

                if (selected != null) {
                    if (!selected.name().equals(current)) {
                        model.setConstant(fullKey, selected.name());
                    }
                    if (!selected.fields().isEmpty()) {
                        initRequiredSelectDefaults(selected.fields(), fullKey + "." + selected.name());
                    }
                }
            }
        }
    }

    private HBox createInputPinRow(String fullKey, Field<?> field) {
        Circle pin = new Circle(6, Color.web(PortHelper.pinColorHex(field)));
        pin.getStyleClass().add("port-pin");
        pin.setCursor(Cursor.CROSSHAIR);
        Tooltip.install(pin, new Tooltip(
                "Input: " + fullKey + " (" + PortHelper.typeLabel(field) + ")"));
        inputPins.put(fullKey, pin);

        Label lbl = new Label(field.getName() + (field.isRequired() ? "*" : ""));
        lbl.getStyleClass().add("port-label");

        HBox row = new HBox(6, pin, lbl);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private HBox createOutputPinRow(Field<?> field) {
        boolean activator = PortHelper.isActivatorOutput(field);
        Circle pin = new Circle(6, Color.web(PortHelper.pinColorHex(field)));
        pin.getStyleClass().add("port-pin");
        if (activator) {
            pin.getStyleClass().add("activator-pin");
        }
        pin.setCursor(Cursor.CROSSHAIR);

        String hint = activator
                ? "Uscita attivazione: trascina su un blocco per attivarlo"
                : "Trascina per collegare: " + field.getName() + " (" + PortHelper.typeLabel(field) + ")";
        Tooltip.install(pin, new Tooltip(hint));
        outputPins.put(field.getName(), pin);

        pin.setOnMousePressed(e -> {
            e.consume();
            listener.onStartWire(this, field.getName(), pin, e.getSceneX(), e.getSceneY());
        });
        pin.setOnMouseDragged(e -> {
            e.consume();
            listener.onDragWire(e.getSceneX(), e.getSceneY());
        });
        pin.setOnMouseReleased(e -> {
            e.consume();
            listener.onEndWire(e.getSceneX(), e.getSceneY());
        });

        Label lbl = new Label(activator ? field.getName() + " ▶" : field.getName());
        lbl.getStyleClass().add(activator ? "activator-port-label" : "port-label");

        HBox row = new HBox(6, lbl, pin);
        row.setAlignment(Pos.CENTER_RIGHT);
        return row;
    }

    /**
     * Punto di aggancio per i cavi attivatore: bordo sinistro all'altezza centrale dell'header.
     */
    public Point2D getActivatorAnchorIn(Node coordinateSpace) {
        double anchorY = header.getHeight() > 0 ? header.getHeight() / 2.0 : 18.0;
        return coordinateSpace.sceneToLocal(localToScene(0, anchorY));
    }

    public void setSelected(boolean selected) {
        getStyleClass().remove("block-node-selected");
        if (selected) {
            getStyleClass().add("block-node-selected");
        }
    }

    public void refreshVisualState() {
        titleLabel.setText(model.getCustomTitle());
        setOpacity(model.getStatus() == EditorNode.Status.SKIPPED ? 0.65 : 1.0);
        statusDot.setFill(switch (model.getStatus()) {
            case IDLE    -> Color.web("#7d818c");
            case RUNNING -> Color.web("#74aef0");
            case SUCCESS -> Color.web("#8fe0b4");
            case SKIPPED -> Color.web("#5a5d66");
            case ERROR   -> Color.web("#ff6d5a");
        });
    }

    public EditorNode getModel() { return model; }
    public Map<String, Circle> getInputPins() { return Collections.unmodifiableMap(inputPins); }
    public Map<String, Circle> getOutputPins() { return Collections.unmodifiableMap(outputPins); }
}