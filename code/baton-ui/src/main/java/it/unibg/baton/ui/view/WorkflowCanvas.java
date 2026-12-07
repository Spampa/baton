package it.unibg.baton.ui.view;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

import it.unibg.baton.ui.model.EditorConnection;
import it.unibg.baton.ui.model.EditorGraph;
import it.unibg.baton.ui.model.EditorNode;
import javafx.geometry.Point2D;
import javafx.scene.control.Alert;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.CubicCurve;

public class WorkflowCanvas extends Pane implements BlockNodeView.InteractionListener {

    private static final double PIN_SNAP_RADIUS = 18.0;

    private final EditorGraph graph;
    private final Pane wiresLayer = new Pane();
    private final Pane nodesLayer = new Pane();

    private final Map<EditorNode, BlockNodeView> nodeViews = new HashMap<>();
    private final Map<EditorConnection, ConnectionCurveView> curveViews = new HashMap<>();

    private BlockNodeView selectedView;
    private Consumer<EditorNode> onSelectionChanged = n -> {};
    private Runnable onGraphMutated = () -> {};

    // Stato per la curva temporanea durante il trascinamento di un cavo
    private CubicCurve previewCurve;
    private BlockNodeView dragFromView;
    private String dragOutKey;
    private Circle dragFromPin;

    public WorkflowCanvas(EditorGraph graph) {
        this.graph = graph;
        getStyleClass().add("blueprint-canvas");

        wiresLayer.setPickOnBounds(false);
        nodesLayer.setPickOnBounds(false);
        getChildren().addAll(wiresLayer, nodesLayer);

        setOnMousePressed(e -> {
            if (e.getTarget() == this) {
                selectNode(null);
            }
        });
    }

    public void setOnSelectionChanged(Consumer<EditorNode> listener) {
        this.onSelectionChanged = listener;
    }

    public void setOnGraphMutated(Runnable listener) {
        this.onGraphMutated = listener;
    }

    public void addBlockNode(EditorNode node) {
        BlockNodeView view = new BlockNodeView(node, this);
        nodeViews.put(node, view);
        nodesLayer.getChildren().add(view);
        selectNode(view);
    }

    public void rebuildWires() {
        wiresLayer.getChildren().clear();
        curveViews.clear();
        for (EditorConnection conn : graph.getConnections()) {
            addWireView(conn);
        }
    }

    public void refreshAllNodes() {
        nodeViews.values().forEach(BlockNodeView::refreshVisualState);
    }

    public void clearAll() {
        graph.clear();
        nodeViews.clear();
        curveViews.clear();
        wiresLayer.getChildren().clear();
        nodesLayer.getChildren().clear();
        selectNode(null);
    }

    private void addWireView(EditorConnection conn) {
        BlockNodeView fromView = nodeViews.get(conn.fromNode());
        BlockNodeView toView = nodeViews.get(conn.toNode());
        if (fromView == null || toView == null) {
            return;
        }
        ConnectionCurveView curve = new ConnectionCurveView(conn, this, fromView, toView, () -> {
            graph.disconnect(conn);
            rebuildWires();
            onGraphMutated.run();
        });
        curveViews.put(conn, curve);
        wiresLayer.getChildren().add(curve);
    }

    private void selectNode(BlockNodeView view) {
        if (selectedView != null) {
            selectedView.setSelected(false);
        }
        selectedView = view;
        if (selectedView != null) {
            selectedView.setSelected(true);
            onSelectionChanged.accept(selectedView.getModel());
        } else {
            onSelectionChanged.accept(null);
        }
    }

    @Override
    public void onSelect(BlockNodeView nodeView) {
        selectNode(nodeView);
    }

    @Override
    public void onDelete(BlockNodeView nodeView) {
        EditorNode model = nodeView.getModel();
        graph.removeNode(model);
        nodeViews.remove(model);
        nodesLayer.getChildren().remove(nodeView);
        if (selectedView == nodeView) {
            selectNode(null);
        }
        rebuildWires();
        onGraphMutated.run();
    }

    @Override
    public void onStartWire(BlockNodeView fromView, String outKey, Circle outPin, double sceneX, double sceneY) {
        this.dragFromView = fromView;
        this.dragOutKey = outKey;
        this.dragFromPin = outPin;

        previewCurve = new CubicCurve();
        previewCurve.getStyleClass().add("preview-curve");
        previewCurve.setFill(Color.TRANSPARENT);
        previewCurve.setMouseTransparent(true);
        wiresLayer.getChildren().add(previewCurve);

        onDragWire(sceneX, sceneY);
    }

    @Override
    public void onDragWire(double sceneX, double sceneY) {
        if (previewCurve == null || dragFromPin == null) {
            return;
        }
        Point2D start = sceneToLocal(dragFromPin.localToScene(0, 0));
        Point2D end = sceneToLocal(sceneX, sceneY);
        ConnectionCurveView.applySmoothBezier(previewCurve, start.getX(), start.getY(), end.getX(), end.getY());
    }

    @Override
    public void onEndWire(double sceneX, double sceneY) {
        if (previewCurve != null) {
            wiresLayer.getChildren().remove(previewCurve);
            previewCurve = null;
        }

        Point2D dropPoint = sceneToLocal(sceneX, sceneY);
        BlockNodeView targetView = null;
        String targetInKey = null;

        // Cerca il pin di input più vicino entro PIN_SNAP_RADIUS
        for (BlockNodeView candidate : nodeViews.values()) {
            for (Map.Entry<String, Circle> pinEntry : candidate.getInputPins().entrySet()) {
                Point2D pinCenter = sceneToLocal(pinEntry.getValue().localToScene(0, 0));
                if (pinCenter.distance(dropPoint) <= PIN_SNAP_RADIUS) {
                    targetView = candidate;
                    targetInKey = pinEntry.getKey();
                    break;
                }
            }
            if (targetView != null) {
                break;
            }
        }

        if (targetView != null && dragFromView != null) {
            try {
                graph.connect(dragFromView.getModel(), dragOutKey, targetView.getModel(), targetInKey);
                rebuildWires();
                onGraphMutated.run();
            } catch (IllegalArgumentException ex) {
                // RF-02: alert a schermo senza mandare in crash l'app
                Alert alert = new Alert(Alert.AlertType.WARNING);
                alert.setTitle("Collegamento non valido");
                alert.setHeaderText("Impossibile collegare le due porte");
                alert.setContentText(ex.getMessage());
                alert.showAndWait();
            }
        }

        dragFromView = null;
        dragOutKey = null;
        dragFromPin = null;
    }
}
