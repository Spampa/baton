package it.unibg.baton.ui.view;

import it.unibg.baton.ui.model.EditorConnection;
import javafx.application.Platform;
import javafx.geometry.Point2D;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseButton;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.CubicCurve;

public class ConnectionCurveView extends CubicCurve {

    private final EditorConnection connection;
    private final Node coordinateSpace;
    private final Circle fromPin;
    private final Circle toPin;

    public ConnectionCurveView(
            EditorConnection connection,
            Node coordinateSpace,
            BlockNodeView fromView,
            BlockNodeView toView,
            Runnable onDeleteRequested) {

        this.connection = connection;
        this.coordinateSpace = coordinateSpace;
        this.fromPin = fromView.getOutputPins().get(connection.outKey());
        this.toPin = toView.getInputPins().get(connection.inKey());

        getStyleClass().add(connection.isActivator() ? "activator-curve" : "connection-curve");
        setFill(Color.TRANSPARENT);
        setStrokeWidth(2.6);
        setCursor(Cursor.HAND);

        String targetDesc = connection.isActivator()
                ? connection.toNode().getCustomTitle() + " [attiva]"
                : connection.toNode().getCustomTitle() + "." + connection.inKey();

        Tooltip.install(this, new Tooltip(
                connection.fromNode().getCustomTitle() + "." + connection.outKey()
                        + " → " + targetDesc
                        + "\n(Click destro per rimuovere)"));

        setOnMouseClicked(e -> {
            if (e.getButton() == MouseButton.SECONDARY) {
                e.consume();
                onDeleteRequested.run();
            }
        });

        fromView.layoutXProperty().addListener((o, a, b) -> updatePosition());
        fromView.layoutYProperty().addListener((o, a, b) -> updatePosition());
        fromView.heightProperty().addListener((o, a, b) -> updatePosition());
        toView.layoutXProperty().addListener((o, a, b) -> updatePosition());
        toView.layoutYProperty().addListener((o, a, b) -> updatePosition());
        toView.heightProperty().addListener((o, a, b) -> updatePosition());

        Platform.runLater(this::updatePosition);
    }

    public void updatePosition() {
        if (fromPin == null || toPin == null || fromPin.getScene() == null || toPin.getScene() == null) {
            return;
        }
        Point2D start = coordinateSpace.sceneToLocal(fromPin.localToScene(0, 0));
        Point2D end = coordinateSpace.sceneToLocal(toPin.localToScene(0, 0));
        applySmoothBezier(this, start.getX(), start.getY(), end.getX(), end.getY());
    }

    public static void applySmoothBezier(CubicCurve curve, double sx, double sy, double ex, double ey) {
        double dx = Math.max(60, Math.abs(ex - sx) * 0.5);
        curve.setStartX(sx);
        curve.setStartY(sy);
        curve.setControlX1(sx + dx);
        curve.setControlY1(sy);
        curve.setControlX2(ex - dx);
        curve.setControlY2(ey);
        curve.setEndX(ex);
        curve.setEndY(ey);
    }

    public EditorConnection getConnection() {
        return connection;
    }
}