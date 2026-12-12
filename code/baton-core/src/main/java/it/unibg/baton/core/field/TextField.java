package it.unibg.baton.core.field;

/**
 * Campo di testo. Accetta qualsiasi valore non vuoto, convertendolo in stringa.
 */
public final class TextField extends Field<String> {
	/**
	 * @param name nome del campo
	 * @param description descrizione del campo
	 * @param isRequired {@code true} se il campo è obbligatorio
	 */
	public TextField(String name, String description, boolean isRequired) {
		super(name, description, isRequired, String.class);
	}

	/**
	 * Restituisce la stringa invariata, senza rimuovere gli spazi.
	 *
	 * @throws FieldParseException se la stringa è vuota o contiene solo spazi
	 */
	@Override
	public String parse(String raw) throws FieldParseException {
	    if (raw == null || raw.isBlank()) {
	    	throw new FieldParseException(this, raw, "value is empty");
	    }
	    
		return raw;
	}

	/**
	 * Converte qualsiasi valore con {@link String#valueOf(Object)}, così ad esempio un numero
	 * può essere collegato a un campo di testo.
	 *
	 * @throws FieldParseException se la rappresentazione testuale è vuota
	 */
	@Override
	public String coerce(Object value) throws FieldParseException {
	    return parse(String.valueOf(value));   // qualsiasi valore va bene come testo così da peremttere il parsaing automatico di valori numerici in testo
	}
}
