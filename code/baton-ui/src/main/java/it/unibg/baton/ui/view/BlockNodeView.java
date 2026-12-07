package it.unibg.baton.ui.view;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import it.unibg.baton.core.field.Field;
import it.unibg.baton.ui.model.EditorNode;
import it.unibg.baton.ui.model.PortHelper;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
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
    private final Label titleLabel = new Label();
    private final Circle statusDot = new Circle(5);
    private final Map<String, Circle> inputPins = new LinkedHashMap<>();
    private final Map<String, Circle> outputPins = new LinkedHashMap<>();

    private double dragOffsetX;
    private double dragOffsetY;

    public BlockNodeView(EditorNode model, InteractionListener listener) {
        this.model = model;
        getStyleClass().add("block-node");
        setPrefWidth(220);
        setLayoutX(model.getX());
        setLayoutY(model.getY());

        // Header
        HBox header = new HBox(8);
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

        header.getChildren().addAll(statusDot, titleLabel, deleteBtn);

        // Corpo con colonna input (sinistra) e colonna output (destra)
        HBox body = new HBox(12);
        body.setPadding(new Insets(10, 8, 10, 8));

        VBox inputsCol = new VBox(8);
        inputsCol.setAlignment(Pos.CENTER_LEFT);
        for (Field<?> f : PortHelper.topLevelFields(model.getBlock().getInputPort())) {
            inputsCol.getChildren().add(createInputPinRow(f));
        }

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        VBox outputsCol = new VBox(8);
        outputsCol.setAlignment(Pos.CENTER_RIGHT);
        for (Field<?> f : PortHelper.topLevelFields(model.getBlock().getOutputPort())) {
            outputsCol.getChildren().add(createOutputPinRow(f, listener));
        }

        body.getChildren().addAll(inputsCol, spacer, outputsCol);
        getChildren().addAll(header, body);

        // Drag dell'intera card
        setOnMousePressed(e -> {
            listener.onSelect(this);
            dragOffsetX = e.getSceneX() - getLayoutX();
            dragOffsetY = e.getSceneY() - getLayoutY();
            toFront();
        });

        setOnMouseDragged(e -> {
            double nx = Math.max(0, e.getSceneX() - dragOffsetX);
            double ny = Math.max(0, e.getSceneY() - dragOffsetY);
            setLayoutX(nx);
            setLayoutY(ny);
            model.setX(nx);
            model.setY(ny);
        });

        refreshVisualState();
    }

    private HBox createInputPinRow(Field<?> field) {
        Circle pin = new Circle(6, Color.web(PortHelper.pinColorHex(field)));
        pin.getStyleClass().add("port-pin");
        pin.setCursor(Cursor.CROSSHAIR);
        Tooltip.install(pin, new Tooltip("Input: " + field.getName() + " (" + PortHelper.typeLabel(field) + ")"));
        inputPins.put(field.getName(), pin);

        Label lbl = new Label(field.getName() + (field.isRequired() ? "*" : ""));
        lbl.getStyleClass().add("port-label");

        HBox row = new HBox(6, pin, lbl);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private HBox createOutputPinRow(Field<?> field, InteractionListener listener) {
        Circle pin = new Circle(6, Color.web(PortHelper.pinColorHex(field)));
        pin.getStyleClass().add("port-pin");
        pin.setCursor(Cursor.CROSSHAIR);
        Tooltip.install(pin, new Tooltip("Trascina per collegare: " + field.getName()
                + " (" + PortHelper.typeLabel(field) + ")"));
        outputPins.put(field.getName(), pin);

        // Trascinamento cavo dal pin di output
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

        Label lbl = new Label(field.getName());
        lbl.getStyleClass().add("port-label");

        HBox row = new HBox(6, lbl, pin);
        row.setAlignment(Pos.CENTER_RIGHT);
        return row;
    }

    public void setSelected(boolean selected) {
        getStyleClass().remove("block-node-selected");
        if (selected) {
            getStyleClass().add("block-node-selected");
        }
    }

    public void refreshVisualState() {
        titleLabel.setText(model.getCustomTitle());
        statusDot.setFill(switch (model.getStatus()) {
            case IDLE    -> Color.web("#94a3b8");
            case RUNNING -> Color.web("#38bdf8");
            case SUCCESS -> Color.web("#22c55e");
            case ERROR   -> Color.web("#ef4444");
        });
    }

    public EditorNode getModel() { return model; }
    public Map<String, Circle> getInputPins() { return Collections.unmodifiableMap(inputPins); }
    public Map<String, Circle> getOutputPins() { return Collections.unmodifiableMap(outputPins); }
}
