package it.unibg.baton.persistence;

/**
 * Errore durante l'accesso al database o ai file di esportazione.
 *
 * <p>È unchecked: la UI la intercetta in un solo punto per mostrare un alert,
 * senza far crashare l'applicazione (RNF-02).</p>
 */
public class PersistenceException extends RuntimeException {
	private static final long serialVersionUID = 1L;

	public PersistenceException(String message) {
		super(message);
	}

	public PersistenceException(String message, Throwable cause) {
		super(message, cause);
	}
}
