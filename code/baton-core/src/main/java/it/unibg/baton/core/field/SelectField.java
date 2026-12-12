package it.unibg.baton.core.field;
import java.util.List;

/**
 * Campo a scelta tra un insieme di {@link Option}. Il valore è il nome dell'opzione scelta.
 * <p>
 * Ogni opzione può avere dei campi annidati, raggiungibili nella porta con la chiave
 * {@code nomeSelect.nomeOpzione.nomeCampo} e validati solo se l'opzione è selezionata.
 */
public final class SelectField extends Field<String> {
    private final List<Option> options;

	/**
	 * @param name nome del campo
	 * @param description descrizione del campo
	 * @param isRequired {@code true} se il campo è obbligatorio
	 * @param options opzioni disponibili, nell'ordine in cui vanno mostrate
	 * @throws IllegalArgumentException se non ci sono opzioni o se due opzioni hanno lo stesso nome
	 */
	public SelectField(String name, String description, boolean isRequired, List<Option> options) {
		super(name, description, isRequired, String.class);
		
        if (options == null || options.isEmpty()) {
        	throw new IllegalArgumentException("SelectField requires at least one option");
        } 
        if (options.stream().map(Option::name).distinct().count() != options.size()) {
        	throw new IllegalArgumentException("SelectField options must be unique");
        }
        
        this.options = List.copyOf(options);
    }

    /**
     * @return nome dell'opzione, senza spazi iniziali e finali
     * @throws FieldParseException se la stringa è vuota o non corrisponde a nessuna opzione
     */
    @Override
    public String parse(String raw) throws FieldParseException {
        if (raw == null || raw.isBlank()) {
        	throw new FieldParseException(this, raw, "value is empty");
        }
        
        String value = raw.trim();
        if (!this.contains(value)) {
            throw new FieldParseException(this, raw,
            		"not a valid option (allowed: " + String.join(", ", getOptionNames()) + ")");
        }

        return value;
    }
    
    private boolean contains(String name) {
    	for(Option option : options) {
    		if(option.name().equals(name)) {
    			return true;
    		}
    	}
    	return false;
    }
    
    /**
     * @return nomi delle opzioni, nell'ordine di dichiarazione
     */
    public List<String> getOptionNames() {
        return options.stream().map(Option::name).toList();
    }

    /**
     * @return lista immutabile delle opzioni, nell'ordine di dichiarazione
     */
    public List<Option> getOptions() {
        return options;
    }

    /**
     * @param fieldName nome dell'opzione
     * @return campi annidati dell'opzione, oppure una lista vuota se l'opzione non esiste
     */
    public List<Field<?>> fieldFor(String fieldName) {
    	for(Option option : options) {
    		if(option.name().equals(fieldName)) {
    			return option.fields();
    		}
    	}
    	return List.of(); // empty list
    }
	
}
