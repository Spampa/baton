package it.unibg.baton.core.engine;

/**
 * Segnala che un {@link Workflow} non contiene un nodo con l'id richiesto.
 */
public class NodeNotFoundException extends IllegalArgumentException {
	private static final long serialVersionUID = 1L;

	/**
	 * @param id id del nodo non trovato
	 */
	public NodeNotFoundException(int id) {
		super("No node with id " + id + " in this workflow");
	}
}
