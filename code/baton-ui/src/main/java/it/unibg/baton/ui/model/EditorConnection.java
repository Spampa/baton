package it.unibg.baton.ui.model;

import java.util.Objects;

public record EditorConnection(
        EditorNode fromNode,
        String outKey,
        EditorNode toNode,
        String inKey,
        Kind kind
) {
    public enum Kind {
        DATA, ACTIVATOR
    }

    public static final String ACTIVATOR_IN_KEY = "$activate";

    public EditorConnection {
        Objects.requireNonNull(fromNode, "fromNode must not be null");
        Objects.requireNonNull(outKey, "outKey must not be null");
        Objects.requireNonNull(toNode, "toNode must not be null");
        Objects.requireNonNull(inKey, "inKey must not be null");
        Objects.requireNonNull(kind, "kind must not be null");
    }

    public EditorConnection(EditorNode fromNode, String outKey, EditorNode toNode, String inKey) {
        this(fromNode, outKey, toNode, inKey, Kind.DATA);
    }

    public static EditorConnection activator(EditorNode fromNode, String outKey, EditorNode toNode) {
        return new EditorConnection(fromNode, outKey, toNode, ACTIVATOR_IN_KEY, Kind.ACTIVATOR);
    }

    public boolean isActivator() {
        return kind == Kind.ACTIVATOR;
    }

    public boolean isData() {
        return kind == Kind.DATA;
    }

    public boolean targets(EditorNode node, String inKey) {
        return isData() && this.toNode.equals(node) && this.inKey.equals(inKey);
    }

    public boolean activates(EditorNode node) {
        return isActivator() && this.toNode.equals(node);
    }

    public boolean involves(EditorNode node) {
        return fromNode.equals(node) || toNode.equals(node);
    }
}