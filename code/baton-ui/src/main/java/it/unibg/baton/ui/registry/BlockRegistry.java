package it.unibg.baton.ui.registry;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

import it.unibg.baton.core.block.Block;
import it.unibg.baton.core.block.BlockFactory;

/**
 * Blocchi mostrati nella palette. L'elenco arriva dal registro di baton-core: qui si
 * aggiungono solo nome visualizzato, categoria e ordine.
 */
public class BlockRegistry {

    public record BlockEntry(String displayName, String category, Supplier<Block> factory) {}

    private record Label(String displayName, String category) {}

    private static final String DEFAULT_CATEGORY = "Altro";

    /** Tipo del blocco nel core → etichetta. L'ordine è quello della palette. */
    private static final Map<String, Label> LABELS = new LinkedHashMap<>();
    static {
        LABELS.put("TriggerBlock", new Label("Avvio Manuale (Trigger)", "Controllo"));
        LABELS.put("ConditionBlock", new Label("Condizione (If / Else)", "Controllo"));
        LABELS.put("OperationalBlock", new Label("Calcolo Matematico", "Elaborazione"));
        LABELS.put("RandomNumberBlock", new Label("Numero Casuale", "Elaborazione"));
        LABELS.put("StringManipulationBlock", new Label("Manipolazione Testo", "Elaborazione"));
        LABELS.put("ParserBlock", new Label("Testo in Numero", "Elaborazione"));
        LABELS.put("FileReaderBlock", new Label("Leggi File", "I/O"));
        LABELS.put("FileWriterBlock", new Label("Scrivi su File", "I/O"));
        LABELS.put("HttpBlock", new Label("Richiesta HTTP", "I/O"));
    }

    private final Map<String, BlockEntry> entries = new LinkedHashMap<>();
    private final it.unibg.baton.core.block.BlockRegistry coreRegistry;

    public BlockRegistry() {
        this(it.unibg.baton.core.block.BlockRegistry.withDefaults());
    }

    BlockRegistry(it.unibg.baton.core.block.BlockRegistry coreRegistry) {
        this.coreRegistry = coreRegistry;

        LABELS.forEach((type, label) -> {
            if (coreRegistry.getTypes().contains(type)) {
                addEntry(type, label);
            }
        });
        // I blocchi del core senza etichetta compaiono comunque, in fondo e col nome del tipo
        for (String type : coreRegistry.getTypes()) {
            if (!LABELS.containsKey(type)) {
                addEntry(type, new Label(type, DEFAULT_CATEGORY));
            }
        }
    }

    private void addEntry(String type, Label label) {
        entries.put(label.displayName(),
                new BlockEntry(label.displayName(), label.category(), () -> coreRegistry.create(type)));
    }

    public Map<String, BlockEntry> getAll() {
        return Collections.unmodifiableMap(entries);
    }

    public Block create(String displayName) {
        BlockEntry entry = entries.get(displayName);
        if (entry == null) {
            throw new IllegalArgumentException("Blocco sconosciuto: " + displayName);
        }
        return entry.factory().get();
    }

    /** Restituisce la BlockFactory di baton-core, usata anche dalla persistenza. */
    public BlockFactory getCoreBlockFactory() {
        return coreRegistry;
    }
}
