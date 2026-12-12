package it.unibg.baton.core.block;

import java.util.List;
import java.util.Map;

import it.unibg.baton.core.field.Field;

/**
 * Unità di elaborazione di un workflow. Dichiara una {@link Port} di input e una di output
 * e implementa la propria logica in {@link #exec(Input)}.
 * <p>
 * L'esecuzione passa sempre da {@link #run(Map)}, che valida gli input prima di
 * {@code exec} e gli output dopo.
 */
public abstract class Block {
	private final String name;
	private final String description;

	private final Port inputPort;
	private final Port outputPort;

	/**
	 * @param name nome del blocco
	 * @param description descrizione del blocco
	 * @param inputs campi di input, nell'ordine in cui vanno mostrati
	 * @param outputs campi di output, nell'ordine in cui vanno mostrati
	 * @throws IllegalArgumentException se una porta contiene chiavi duplicate
	 */
	public Block(String name, String description, List<Field<?>> inputs, List<Field<?>> outputs) {
		this.name = name;
		this.description = description;
		this.inputPort = new Port(inputs);
		this.outputPort = new Port(outputs);
	}

	/**
	 * @return porta di input del blocco
	 */
	public Port getInputPort() {
		return inputPort;
	}

	/**
	 * @return porta di output del blocco
	 */
	public Port getOutputPort() {
		return outputPort;
	}

	/**
	 * Valida gli input, esegue il blocco e valida gli output.
	 *
	 * @param values valori di input indicizzati per chiave in notazione puntata
	 * @return output validati, indicizzati per chiave in notazione puntata
	 * @throws ValidationException se input o output non superano la validazione
	 * @throws IllegalStateException se {@link #exec(Input)} restituisce {@code null}
	 */
	// trattiamo i field come hashmap di String, Object dove String è il nome del capo
	public final Map<String, Object> run(Map<String, Object> values) throws ValidationException {
	    Map<String, Object> out = exec(new Input(inputPort.validate(values), this.inputPort.getIndex()));
	    if(out == null) {
	    	throw new IllegalStateException("Block '%s' returned null from exec()".formatted(name));
	    }
	    return outputPort.validate(out);
	}
	
	/**
	 * Logica del blocco. Viene chiamata solo con input già validati.
	 *
	 * @param in input validati
	 * @return output del blocco, indicizzati per chiave in notazione puntata; non {@code null}
	 */
	protected abstract Map<String, Object> exec(Input in);

	/**
	 * @return nome del blocco
	 */
	public String getName() {
		return name;
	}

	/**
	 * @return descrizione del blocco
	 */
	public String getDescription() {
		return description;
	}

	/**
	 * Legge un valore top-level da una mappa e lo converte nel tipo del campo.
	 *
	 * @param <T> tipo del campo
	 * @param in mappa dei valori
	 * @param field campo da leggere
	 * @return valore del campo, oppure {@code null} se assente
	 * @throws ClassCastException se il valore non è del tipo del campo
	 */
	// get the value with cast
	protected static <T> T get(Map<String, Object> in, Field<T> field) {
	    return field.getType().cast(in.get(field.getName()));
	}

	/**
	 * @param key chiave in notazione puntata
	 * @return {@code true} se la porta di input contiene la chiave
	 */
	public boolean input(String key) {
		return inputPort.getIndex().get(key) != null;
	}

	/**
	 * @param key chiave in notazione puntata
	 * @return {@code true} se la porta di output contiene la chiave
	 */
	public boolean output(String key) {
		return outputPort.getIndex().get(key) != null;
	}
}
