package it.unibg.baton.persistence;

/**
 * Esiste già un progetto, o un flow chart nello stesso progetto, con lo stesso nome
 * (il confronto ignora maiuscole e minuscole).
 */
public class DuplicateNameException extends PersistenceException {
	private static final long serialVersionUID = 1L;

	public DuplicateNameException(String message) {
		super(message);
	}
}
