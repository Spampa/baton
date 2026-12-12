package it.unibg.baton.core.field;

/**
 * Campo booleano. Accetta come testo {@code true/yes/1} e {@code false/no/0}, senza distinzione
 * tra maiuscole e minuscole.
 */
public final class BooleanField extends Field<Boolean> {
	/**
	 * @param name nome del campo
	 * @param description descrizione del campo
	 * @param isRequired {@code true} se il campo è obbligatorio
	 */
	public BooleanField(String name, String description, boolean isRequired) {
		super(name, description, isRequired, Boolean.class);
	}

	/**
	 * @throws FieldParseException se la stringa è vuota o non è un valore booleano riconosciuto
	 */
	@Override
	public Boolean parse(String raw) throws FieldParseException {
	    if (raw == null || raw.isBlank()) {
	    	throw new FieldParseException(this, raw, "value is empty");
	    }
	    
	    return switch (raw.trim().toLowerCase()) {
	        case "true", "yes", "1" -> true;
	        case "false", "no", "0" -> false;
	        default -> throw new FieldParseException(this, raw,
	                "not a valid boolean (expected 'true' or 'false')");
	    };
	}
}
