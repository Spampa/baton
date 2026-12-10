package it.unibg.baton.persistence.model;

/**
 * Attivazione: il nodo {@code targetNode} viene eseguito solo se il nodo {@code activatorNode}
 * espone l'uscita {@code exitName} (per esempio il ramo {@code then} di un blocco condizione).
 */
public record Activation(int activatorNode, String exitName, int targetNode) {

	public Activation {
		Checks.nodeId(activatorNode, "Activator node");
		Checks.nodeId(targetNode, "Target node");
		exitName = Checks.key(exitName, "Exit name");
		if (activatorNode == targetNode) {
			throw new IllegalArgumentException("A node cannot activate itself: " + activatorNode);
		}
	}
}
