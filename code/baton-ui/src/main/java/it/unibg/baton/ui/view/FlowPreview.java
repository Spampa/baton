package it.unibg.baton.ui.view;

import it.unibg.baton.persistence.model.Activation;
import it.unibg.baton.persistence.model.FlowChart;
import it.unibg.baton.persistence.model.Link;
import it.unibg.baton.persistence.model.NodeData;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.CubicCurve;
import javafx.scene.shape.Rectangle;

/** Miniatura in sola lettura di un flow: blocchi e collegamenti nelle posizioni reali, in scala. */
final class FlowPreview extends Pane {

    private static final double NODE_WIDTH = 255;
    private static final double NODE_HEIGHT = 120;
    private static final double MARGIN = 14;
    private static final double MAX_SCALE = 0.24;
    private static final double MIN_ICON_HEIGHT = 18;

    /** @param flow flow da disegnare, {@code null} per una miniatura vuota */
    FlowPreview(FlowChart flow, double width, double height) {
        getStyleClass().add("flow-preview");
        setMinSize(width, height);
        setPrefSize(width, height);
        setMaxSize(width, height);
        setClip(new Rectangle(width, height));

        if (flow != null && !flow.nodes().isEmpty()) {
            draw(flow, width, height);
        }
    }

    private void draw(FlowChart flow, double width, double height) {
        double minX = flow.nodes().stream().mapToDouble(NodeData::x).min().orElse(0);
        double minY = flow.nodes().stream().mapToDouble(NodeData::y).min().orElse(0);
        double graphWidth = flow.nodes().stream().mapToDouble(NodeData::x).max().orElse(0) - minX + NODE_WIDTH;
        double graphHeight = flow.nodes().stream().mapToDouble(NodeData::y).max().orElse(0) - minY + NODE_HEIGHT;

        double scale = Math.min(MAX_SCALE, Math.min(
                (width - 2 * MARGIN) / graphWidth,
                (height - 2 * MARGIN) / graphHeight));
        double offsetX = (width - graphWidth * scale) / 2 - minX * scale;
        double offsetY = (height - graphHeight * scale) / 2 - minY * scale;

        for (Link link : flow.links()) {
            addWire(flow, link.sourceNode(), link.targetNode(), "connection-curve", scale, offsetX, offsetY);
        }
        for (Activation act : flow.activations()) {
            addWire(flow, act.activatorNode(), act.targetNode(), "activator-curve", scale, offsetX, offsetY);
        }
        for (NodeData node : flow.nodes()) {
            StackPane box = new StackPane();
            box.getStyleClass().add("preview-node");
            box.setPrefSize(NODE_WIDTH * scale, NODE_HEIGHT * scale);
            box.relocate(node.x() * scale + offsetX, node.y() * scale + offsetY);
            if (NODE_HEIGHT * scale >= MIN_ICON_HEIGHT) {
                Region icon = new Region();
                icon.getStyleClass().addAll("block-icon", "icon-" + node.blockType());
                box.getChildren().add(icon);
            }
            getChildren().add(box);
        }
    }

    private void addWire(FlowChart flow, int from, int to, String styleClass,
            double scale, double offsetX, double offsetY) {
        NodeData source = flow.node(from).orElseThrow();
        NodeData target = flow.node(to).orElseThrow();
        double startX = (source.x() + NODE_WIDTH) * scale + offsetX;
        double startY = (source.y() + NODE_HEIGHT / 2) * scale + offsetY;
        double endX = target.x() * scale + offsetX;
        double endY = (target.y() + NODE_HEIGHT / 2) * scale + offsetY;
        double bend = Math.max(10, Math.abs(endX - startX) * 0.5);

        CubicCurve wire = new CubicCurve(startX, startY, startX + bend, startY, endX - bend, endY, endX, endY);
        wire.setFill(null);
        wire.getStyleClass().addAll(styleClass, "preview-wire");
        getChildren().add(wire);
    }
}
