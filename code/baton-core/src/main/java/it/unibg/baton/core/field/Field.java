package it.unibg.baton.core.field;

/**
 * Descrive un campo di una {@link it.unibg.baton.core.block.Port Port}: nome, descrizione,
 * obbligatorietà e tipo Java del valore.
 * <p>
 * Ogni sottoclasse sa trasformare un valore grezzo nel proprio tipo tramite
 * {@link #parse(String)} e {@link #coerce(Object)}.
 *
 * @param <T> tipo Java del valore del campo
 */
public abstract sealed class Field<T> permits NumericField, TextField, BooleanField, SelectField {
    private final String name;
    private final String description;
    private final boolean required;
    private final Class<T> type;

    /**
     * @param name nome del campo; non può essere vuoto né contenere {@code '.'} o spazi
     * @param description descrizione mostrata all'utente
     * @param required {@code true} se il campo deve sempre avere un valore
     * @param type tipo Java del valore
     * @throws IllegalArgumentException se il nome non è valido
     */
    protected Field(String name, String description, boolean required, Class<T> type) {
        if (name == null || name.isBlank() || name.contains(".") || name.contains(" ")) {
            throw new IllegalArgumentException("Invalid field name: " + name);
        }
        this.name = name;
        this.description = description;
        this.required = required;
        this.type = type;
    }

    /** @return nome del campo */
    public final String getName() { return name; }
    /** @return descrizione del campo */
    public final String getDescription() { return description; }
    /** @return {@code true} se il campo è obbligatorio */
    public final boolean isRequired() { return required; }
    /** @return tipo Java del valore del campo */
    public final Class<T> getType() { return type; }

	/**
	 * Converte una stringa nel tipo del campo.
	 *
	 * @param raw valore testuale
	 * @return valore convertito
	 * @throws FieldParseException se la stringa è vuota o non rappresenta un valore valido
	 */
	public abstract T parse(String raw) throws FieldParseException;

	/**
	 * Converte un valore qualsiasi nel tipo del campo. Le stringhe passano sempre da
	 * {@link #parse(String)}; gli oggetti già del tipo corretto vengono restituiti così come sono.
	 *
	 * @param o valore da convertire, non {@code null}
	 * @return valore convertito
	 * @throws FieldParseException se il valore non è convertibile
	 */
	public T coerce(Object o) throws FieldParseException {
		if(o instanceof String s) { // priorità al parsing in raw questo permette alla select di funzionare sempre
			return parse(s);
		} if(getType().isInstance(o)) {
			return getType().cast(o);
		}
		
		throw new FieldParseException(this, String.valueOf(o),
                "expected %s but got %s".formatted(
                        getType().getSimpleName(), o.getClass().getSimpleName()));
	}
}
