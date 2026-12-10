package it.unibg.baton.core.block;

import java.util.Set;

/**
 * Crea i blocchi a partire dal loro tipo (Factory, Design sezione 3.2.1).
 *
 * <p>Il tipo è una stringa stabile che identifica la classe concreta del blocco:
 * l'editor la usa per popolare l'elenco dei blocchi disponibili e la persistenza
 * la salva nel database per ricreare il blocco corretto al caricamento.</p>
 */
public interface BlockFactory {

	/**
	 * Crea una nuova istanza del blocco del tipo indicato.
	 *
	 * @throws IllegalArgumentException se il tipo non è registrato
	 */
	Block create(String type);

	/**
	 * Restituisce il tipo con cui il blocco può essere ricreato tramite {@link #create(String)}.
	 *
	 * @throws IllegalArgumentException se la classe del blocco non è registrata
	 */
	String typeOf(Block block);

	/** Tipi registrati, nell'ordine di registrazione. */
	Set<String> getTypes();
}
