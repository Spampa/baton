package it.unibg.baton.core.field;

/**
 * Segnala che un valore non può essere convertito nel tipo di un {@link Field}
 * o che manca il valore di un campo obbligatorio.
 */
public class FieldParseException extends Exception {
    private static final long serialVersionUID = 1L;

    private final transient Field<?> field;
    private final String rawValue;

    /**
     * @param field campo che ha rifiutato il valore
     * @param rawValue valore rifiutato, in forma testuale; {@code null} se mancante
     * @param reason motivo del rifiuto
     */
    public FieldParseException(Field<?> field, String rawValue, String reason) {
        this(field, rawValue, reason, null);
    }

    /**
     * @param field campo che ha rifiutato il valore
     * @param rawValue valore rifiutato, in forma testuale; {@code null} se mancante
     * @param reason motivo del rifiuto
     * @param cause eccezione originale
     */
    public FieldParseException(Field<?> field, String rawValue, String reason, Throwable cause) {
        super("Field '%s': %s (valore: \"%s\")".formatted(field.getName(), reason, rawValue), cause);
        this.field = field;
        this.rawValue = rawValue;
    }

    /** @return campo che ha rifiutato il valore */
    public Field<?> getField() { return field; }
    /** @return valore rifiutato, in forma testuale; {@code null} se mancante */
    public String getRawValue() { return rawValue; }
}