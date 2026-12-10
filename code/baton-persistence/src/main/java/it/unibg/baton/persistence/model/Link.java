package it.unibg.baton.persistence.model;

/**
 * Collegamento: il campo di uscita {@code sourceKey} del nodo {@code sourceNode} diventa il
 * parametro di ingresso {@code targetKey} del nodo {@code targetNode}.
 */
public record Link(int sourceNode, String sourceKey, int targetNode, String targetKey) {

	public Link {
		Checks.nodeId(sourceNode, "Source node");
		Checks.nodeId(targetNode, "Target node");
		sourceKey = Checks.key(sourceKey, "Source key");
		targetKey = Checks.key(targetKey, "Target key");
		if (sourceNode == targetNode) {
			throw new IllegalArgumentException("A node cannot be linked to itself: " + sourceNode);
		}
	}
}
