package it.unibg.baton.core.engine;

/**
 * Segnala un collegamento non valido tra nodi di un {@link Workflow}: chiave inesistente,
 * attivatore duplicato o collegamento da rimuovere inesistente.
 */
public class ConnectionException extends Exception {
	private static final long serialVersionUID = 1L;

	/**
	 * Collegamento tra un campo di output e un campo di input non valido o inesistente.
	 *
	 * @param out nodo sorgente
	 * @param key1 chiave del campo di output
	 * @param in nodo di destinazione
	 * @param key2 chiave del campo di input
	 */
	public ConnectionException(Node out, String key1, Node in, String key2) {
		super(
			"Failed to connect the output field: " + key1 + " of the node: " + out + " with the field: " + key2 + " of the node " + in
		);
	}

	/**
	 * Costante assegnata a un campo di input inesistente.
	 *
	 * @param in nodo di destinazione
	 * @param key chiave del campo di input
	 */
	public ConnectionException(Node in, String key) {
		super(
			"Failed to set constant value for the input field: " + key + " of the node: " + in + ": the key doesn't exists"
		);
	}

	/**
	 * Disconnessione di un campo di input non collegato al nodo sorgente indicato.
	 *
	 * @param out nodo sorgente
	 * @param in nodo di destinazione
	 * @param key chiave del campo di input
	 */
	public ConnectionException(Node out, Node in, String key) {
		super(
			"Failed to disconnect the input field: " + key + " of the node: " + in + ": the field is not linked to the node: " + out
		);
	}

	/**
	 * Attivatore già registrato sul nodo di destinazione.
	 *
	 * @param activator nodo attivatore
	 * @param exitName chiave di uscita dell'attivatore
	 * @param in nodo di destinazione
	 */
	public ConnectionException(Node activator, String exitName, Node in) {
		super(
			"Failed to connect the exit: " + exitName + " of the activator: " + activator + " to the node: " + in + ": the node is already activated by this activator"
		);
	}
}
