package it.unibg.baton.ui.registry;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

import it.unibg.baton.core.block.Block;
import it.unibg.baton.core.block.FileWriterBlock;
import it.unibg.baton.core.block.OperationalBlock;

public class BlockRegistry {

    public record BlockEntry(String displayName, String category, Supplier<Block> factory) {}

    private final Map<String, BlockEntry> entries = new LinkedHashMap<>();

    public BlockRegistry() {
        register("Calcolo Matematico", "Elaborazione", OperationalBlock::new);
        register("Scrivi su File", "I/O", FileWriterBlock::new);
        // Aggiungi qui gli altri blocchi man mano che vengono pronti su main:
        // register("Trasforma Testo", "Elaborazione", TextTransformationBlock::new);
    }

    public void register(String displayName, String category, Supplier<Block> factory) {
        entries.put(displayName, new BlockEntry(displayName, category, factory));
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
}
