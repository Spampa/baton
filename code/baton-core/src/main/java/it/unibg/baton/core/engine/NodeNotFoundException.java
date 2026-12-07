package it.unibg.baton.core.engine;

public class NodeNotFoundException extends IllegalArgumentException {
	private static final long serialVersionUID = 1L;

	public NodeNotFoundException(int id) {
		super("No node with id " + id + " in this workflow");
	}
}
