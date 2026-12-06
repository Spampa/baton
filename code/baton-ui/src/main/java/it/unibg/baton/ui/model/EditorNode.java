package it.unibg.baton.ui.model;

import java.util.LinkedHashMap;
import java.util.Map;

import it.unibg.baton.core.block.Block;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;

public class EditorNode {

    public enum Status {
        IDLE, RUNNING, SUCCESS, ERROR
    }

    private final String id;
    private final Block block;
    private final DoubleProperty x = new SimpleDoubleProperty(120);
    private final DoubleProperty y = new SimpleDoubleProperty(120);
    private final ObjectProperty<Status> status = new SimpleObjectProperty<>(Status.IDLE);
    private final Map<String, Object> constants = new LinkedHashMap<>();

    private Map<String, Object> lastOutputs = Map.of();
    private String lastError;

    public EditorNode(String id, Block block, double x, double y) {
        this.id = id;
        this.block = block;
        this.x.set(x);
        this.y.set(y);
    }

    public String getId() {
        return id;
    }

    public Block getBlock() {
        return block;
    }

    public double getX() {
        return x.get();
    }

    public void setX(double x) {
        this.x.set(x);
    }

    public DoubleProperty xProperty() {
        return x;
    }

    public double getY() {
        return y.get();
    }

    public void setY(double y) {
        this.y.set(y);
    }

    public DoubleProperty yProperty() {
        return y;
    }

    public Status getStatus() {
        return status.get();
    }

    public void setStatus(Status status) {
        this.status.set(status);
    }

    public ObjectProperty<Status> statusProperty() {
        return status;
    }

    public Map<String, Object> getConstants() {
        return constants;
    }

    public Map<String, Object> getLastOutputs() {
        return lastOutputs;
    }

    public void setLastOutputs(Map<String, Object> lastOutputs) {
        this.lastOutputs = lastOutputs != null ? lastOutputs : Map.of();
    }

    public String getLastError() {
        return lastError;
    }

    public void setLastError(String lastError) {
        this.lastError = lastError;
    }
}