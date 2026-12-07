package it.unibg.baton.ui.model;

import java.util.Objects;

public record EditorConnection(
        EditorNode fromNode,
        String outKey,
        EditorNode toNode,
        String inKey
) {
    public EditorConnection {
        Objects.requireNonNull(fromNode, "fromNode must not be null");
        Objects.requireNonNull(outKey, "outKey must not be null");
        Objects.requireNonNull(toNode, "toNode must not be null");
        Objects.requireNonNull(inKey, "inKey must not be null");
    }
    
    public boolean targets(EditorNode node, String inKey) {
        return this.toNode.equals(node) && this.inKey.equals(inKey);
    }

    public boolean involves(EditorNode node) {
        return fromNode.equals(node) || toNode.equals(node);
    }
}