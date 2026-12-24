package it.unibg.baton.ui.view;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import it.unibg.baton.core.field.Field;
import it.unibg.baton.ui.model.EditorConnection;
import it.unibg.baton.ui.model.EditorGraph;
import it.unibg.baton.ui.model.EditorNode;
import it.unibg.baton.ui.model.PortHelper;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.CubicCurve;
import javafx.scene.shape.Rectangle;
import javafx.scene.transform.Scale;

public class WorkflowCanvas extends Pane implements BlockNodeView.InteractionListener {

    private static final double PIN_SNAP_RADIUS = 18.0;
    private static final double BLOCK_DROP_MARGIN = 6.0;
    private static final double MIN_ZOOM = 0.45;
    private static final double MAX_ZOOM = 1.85;

    private final EditorGraph graph;
    private final Group worldGroup = new Group();
    private final Pane wiresLayer = new Pane();
    private final Pane nodesLayer = new Pane();
    private final Scale zoomTransform = new Scale(1.0, 1.0, 0, 0);

    private final Map<EditorNode, BlockNodeView> nodeViews = new HashMap<>();
    private final Map<EditorConnection, ConnectionCurveView> curveViews = new HashMap<>();

    private BlockNodeView selectedView;
    private Consumer<EditorNode> onSelectionChanged = n -> {};
    private Runnable onGraphMutated = () -> {};

    // Stato per il trascinamento di un cavo
    private CubicCurve previewCurve;
    private BlockNodeView dragFromView;
    private String dragOutKey;
    private Circle dragFromPin;

    // Stato per pan della griglia
    private double panStartSceneX;
    private double panStartSceneY;
    private double panStartTranslateX;
    private double panStartTranslateY;
    private boolean panning;

    public WorkflowCanvas(EditorGraph graph) {
        this.graph = graph;
        getStyleClass().add("blueprint-canvas");
        setFocusTraversable(true);

        // Clipping per impedire che i nodi sbordino su palette/inspector durante zoom/pan
        Rectangle clipRect = new Rectangle();
        clipRect.widthProperty().bind(widthProperty());
        clipRect.heightProperty().bind(heightProperty());
        setClip(clipRect);

        wiresLayer.setPickOnBounds(false);
        nodesLayer.setPickOnBounds(false);
        worldGroup.getTransforms().add(zoomTransform);
        worldGroup.getChildren().addAll(wiresLayer, nodesLayer);
        getChildren().add(worldGroup);

        // Click su sfondo deseleziona; tasto destro/centrale avvia il pan
        setOnMousePressed(e -> {
            requestFocus();
            if (e.getButton() == MouseButton.SECONDARY || e.getButton() == MouseButton.MIDDLE) {
                panning = true;
                panStartSceneX = e.getSceneX();
                panStartSceneY = e.getSceneY();
                panStartTranslateX = worldGroup.getTranslateX();
                panStartTranslateY = worldGroup.getTranslateY();
                e.consume();
                return;
            }
            if (e.getTarget() == this) {
                selectNode(null);
            }
        });

        setOnMouseDragged(e -> {
            if (panning) {
                worldGroup.setTranslateX(panStartTranslateX + (e.getSceneX() - panStartSceneX));
                worldGroup.setTranslateY(panStartTranslateY + (e.getSceneY() - panStartSceneY));
                e.consume();
            }
        });

        setOnMouseReleased(e -> {
            if (panning) {
                panning = false;
                e.consume();
            }
        });

        // Zoom centrato sul puntatore con la rotella del mouse
        setOnScroll(e -> {
            if (e.getDeltaY() == 0) {
                return;
            }
            double factor = e.getDeltaY() > 0 ? 1.1 : 0.9;
            double oldScale = zoomTransform.getX();
            double newScale = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, oldScale * factor));
            if (newScale == oldScale) {
                return;
            }

            Point2D mouseInCanvas = sceneToLocal(e.getSceneX(), e.getSceneY());
            double ratio = newScale / oldScale;
            worldGroup.setTranslateX(mouseInCanvas.getX() - ratio * (mouseInCanvas.getX() - worldGroup.getTranslateX()));
            worldGroup.setTranslateY(mouseInCanvas.getY() - ratio * (mouseInCanvas.getY() - worldGroup.getTranslateY()));
            zoomTransform.setX(newScale);
            zoomTransform.setY(newScale);
            e.consume();
        });

        // Eliminazione nodo selezionato con Canc o Backspace
        setOnKeyPressed(e -> {
            if ((e.getCode() == KeyCode.DELETE || e.getCode() == KeyCode.BACK_SPACE) && selectedView != null) {
                onDelete(selectedView);
                e.consume();
            }
        });
    }

    public void resetViewport() {
        zoomTransform.setX(1.0);
        zoomTransform.setY(1.0);
        worldGroup.setTranslateX(0);
        worldGroup.setTranslateY(0);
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

    public void rebuildAll() {
        nodeViews.values().forEach(BlockNodeView::rebuildPorts);
        rebuildWires();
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
        resetViewport();
        selectNode(null);
    }

    public void loadFromGraph() {
        nodeViews.clear();
        curveViews.clear();
        wiresLayer.getChildren().clear();
        nodesLayer.getChildren().clear();
        resetViewport();
        selectNode(null);

        for (EditorNode node : graph.getNodes()) {
            BlockNodeView view = new BlockNodeView(node, this);
            nodeViews.put(node, view);
            nodesLayer.getChildren().add(view);
        }
        rebuildWires();
    }

    private void addWireView(EditorConnection conn) {
        BlockNodeView fromView = nodeViews.get(conn.fromNode());
        BlockNodeView toView = nodeViews.get(conn.toNode());
        if (fromView == null || toView == null) {
            return;
        }
        ConnectionCurveView curve = new ConnectionCurveView(conn, worldGroup, fromView, toView, () -> {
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
        requestFocus();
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

        Field<?> outField = fromView.getModel().getBlock().getOutputPort().getIndex().get(outKey);
        boolean isAct = PortHelper.isActivatorOutput(outField);

        previewCurve = new CubicCurve();
        previewCurve.getStyleClass().add(isAct ? "activator-preview-curve" : "preview-curve");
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
        Point2D start = worldGroup.sceneToLocal(dragFromPin.localToScene(0, 0));
        Point2D end = worldGroup.sceneToLocal(sceneX, sceneY);
        ConnectionCurveView.applySmoothBezier(previewCurve, start.getX(), start.getY(), end.getX(), end.getY());
    }

    @Override
    public void onEndWire(double sceneX, double sceneY) {
        if (previewCurve != null) {
            wiresLayer.getChildren().remove(previewCurve);
            previewCurve = null;
        }

        if (dragFromView != null && dragOutKey != null) {
            Field<?> outField = dragFromView.getModel().getBlock().getOutputPort().getIndex().get(dragOutKey);
            boolean activatorOutput = PortHelper.isActivatorOutput(outField);
            Point2D dropInWorld = worldGroup.sceneToLocal(sceneX, sceneY);

            try {
                if (activatorOutput) {
                    // Gli attivatori si collegano direttamente al blocco target (Issue #47)
                    BlockNodeView targetView = findBlockAt(dropInWorld, dragFromView);
                    if (targetView != null) {
                        graph.connectActivator(dragFromView.getModel(), dragOutKey, targetView.getModel());
                        rebuildWires();
                        onGraphMutated.run();
                    }
                } else {
                    // Le uscite dati si collegano al pin di input più vicino entro PIN_SNAP_RADIUS
                    BlockNodeView targetView = null;
                    String targetInKey = null;
                    double bestDistance = PIN_SNAP_RADIUS;

                    for (BlockNodeView candidate : nodeViews.values()) {
                        for (Map.Entry<String, Circle> pinEntry : candidate.getInputPins().entrySet()) {
                            Point2D pinCenter = worldGroup.sceneToLocal(pinEntry.getValue().localToScene(0, 0));
                            double dist = pinCenter.distance(dropInWorld);
                            if (dist <= bestDistance) {
                                bestDistance = dist;
                                targetView = candidate;
                                targetInKey = pinEntry.getKey();
                            }
                        }
                    }

                    if (targetView != null) {
                        graph.connect(dragFromView.getModel(), dragOutKey, targetView.getModel(), targetInKey);
                        rebuildWires();
                        onGraphMutated.run();
                    }
                }
            } catch (IllegalArgumentException ex) {
                Alert alert = new Alert(Alert.AlertType.WARNING);
                alert.setTitle("Collegamento non valido");
                alert.setHeaderText("Impossibile collegare le due porte");
                alert.setContentText(ex.getMessage());
                DialogTheme.apply(alert);
                alert.showAndWait();
            }
        }

        dragFromView = null;
        dragOutKey = null;
        dragFromPin = null;
    }

    private BlockNodeView findBlockAt(Point2D worldPoint, BlockNodeView exclude) {
        List<Node> children = nodesLayer.getChildren();
        for (int i = children.size() - 1; i >= 0; i--) {
            if (children.get(i) instanceof BlockNodeView candidate && !candidate.equals(exclude)) {
                Bounds b = candidate.getBoundsInParent();
                if (worldPoint.getX() >= b.getMinX() - BLOCK_DROP_MARGIN
                        && worldPoint.getX() <= b.getMaxX() + BLOCK_DROP_MARGIN
                        && worldPoint.getY() >= b.getMinY() - BLOCK_DROP_MARGIN
                        && worldPoint.getY() <= b.getMaxY() + BLOCK_DROP_MARGIN) {
                    return candidate;
                }
            }
        }
        return null;
    }
}