package it.unibg.baton.core.field;

import java.util.List;

/**
 * Opzione di un {@link SelectField}.
 *
 * @param name nome dell'opzione, usato come valore della select; non può essere vuoto
 *             né contenere {@code '.'} o spazi
 * @param description descrizione mostrata all'utente
 * @param fields campi annidati, validati solo quando l'opzione è selezionata; i nomi devono essere univoci
 */
public record Option(String name, String description, List<Field<?>> fields) {
    /**
     * @throws IllegalArgumentException se il nome non è valido o se due campi annidati hanno lo stesso nome
     */
    public Option {
        if (name == null || name.isBlank() || name.contains(".") || name.contains(" ")) {
            throw new IllegalArgumentException("Invalid option name: " + name);
        }
        
        if (fields.stream().map(Field::getName).distinct().count() != fields.size()) {
        	throw new IllegalArgumentException("Nested field in option must be unique");
        }
    	fields = List.copyOf(fields); 
    }
    
    /**
     * Crea un'opzione senza campi annidati.
     *
     * @param name nome dell'opzione
     * @param description descrizione dell'opzione
     */
    public Option(String name, String description) {
    	this(name, description, List.of());
    }
}
