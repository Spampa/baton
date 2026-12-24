package it.unibg.baton.ui.registry;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

import it.unibg.baton.core.block.Block;
import it.unibg.baton.core.block.BlockFactory;
import it.unibg.baton.core.block.ConditionBlock;
import it.unibg.baton.core.block.FileReaderBlock;
import it.unibg.baton.core.block.FileWriterBlock;
import it.unibg.baton.core.block.OperationalBlock;
import it.unibg.baton.core.block.ParserBlock;
import it.unibg.baton.core.block.RandomNumberBlock;
import it.unibg.baton.core.block.StringManipulationBlock;
import it.unibg.baton.core.block.TriggerBlock;

public class BlockRegistry {

    public record BlockEntry(String displayName, String category, Supplier<Block> factory) {}

    private final Map<String, BlockEntry> entries = new LinkedHashMap<>();
    private final it.unibg.baton.core.block.BlockRegistry coreRegistry =
            new it.unibg.baton.core.block.BlockRegistry();

    public BlockRegistry() {
        register(TriggerBlock.class, "Avvio Manuale (Trigger)", "Controllo", TriggerBlock::new);
        register(ConditionBlock.class, "Condizione (If / Else)", "Controllo", ConditionBlock::new);
        register(OperationalBlock.class, "Calcolo Matematico", "Elaborazione", OperationalBlock::new);
        register(RandomNumberBlock.class, "Numero Casuale", "Elaborazione", RandomNumberBlock::new);
        register(StringManipulationBlock.class, "Manipolazione Testo", "Elaborazione", StringManipulationBlock::new);
        register(ParserBlock.class, "Testo in Numero", "Elaborazione", ParserBlock::new);
        register(FileReaderBlock.class, "Leggi File", "I/O", FileReaderBlock::new);
        register(FileWriterBlock.class, "Scrivi su File", "I/O", FileWriterBlock::new);
    }

    public <T extends Block> void register(
            Class<T> blockClass,
            String displayName,
            String category,
            Supplier<T> factory) {
        coreRegistry.register(blockClass, factory);
        entries.put(displayName, new BlockEntry(displayName, category, factory::get));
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

    /** Restituisce la BlockFactory di baton-core allineata con tutti i blocchi della UI (utile per la persistenza). */
    public BlockFactory getCoreBlockFactory() {
        return coreRegistry;
    }
}