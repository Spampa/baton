package it.unibg.baton.ui.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import it.unibg.baton.core.block.Block;
import it.unibg.baton.core.block.Input;
import it.unibg.baton.core.block.ParserBlock;
import it.unibg.baton.core.block.TriggerBlock;

class BlockRegistryTest {

    @Test
    void showsEveryCoreBlock() {
        BlockRegistry registry = new BlockRegistry();

        Set<String> shown = new HashSet<>();
        registry.getAll().values().forEach(entry ->
                shown.add(registry.getCoreBlockFactory().typeOf(entry.factory().get())));

        assertEquals(it.unibg.baton.core.block.BlockRegistry.withDefaults().getTypes(), shown);
    }

    @Test
    void keepsPaletteOrder() {
        assertEquals(List.of(
                "Avvio Manuale (Trigger)", "Condizione (If / Else)", "Calcolo Matematico", "Numero Casuale",
                "Manipolazione Testo", "Testo in Numero", "Leggi File", "Scrivi su File", "Richiesta HTTP"),
                List.copyOf(new BlockRegistry().getAll().keySet()));
    }

    @Test
    void createsNewBlockFromDisplayName() {
        BlockRegistry registry = new BlockRegistry();

        assertInstanceOf(ParserBlock.class, registry.create("Testo in Numero"));
        assertNotSame(registry.create("Testo in Numero"), registry.create("Testo in Numero"));
        assertThrows(IllegalArgumentException.class, () -> registry.create("Inesistente"));
    }

    @Test
    void coreBlockWithoutLabelIsShownLastWithItsTypeName() {
        BlockRegistry registry = new BlockRegistry(new it.unibg.baton.core.block.BlockRegistry()
                .register(UnlabelledBlock.class, UnlabelledBlock::new)
                .register(TriggerBlock.class, TriggerBlock::new));

        assertEquals(List.of("Avvio Manuale (Trigger)", "UnlabelledBlock"),
                List.copyOf(registry.getAll().keySet()));
        assertInstanceOf(UnlabelledBlock.class, registry.create("UnlabelledBlock"));
    }

    private static class UnlabelledBlock extends Block {
        UnlabelledBlock() {
            super("Unlabelled", "Block without a UI label", List.of(), List.of());
        }

        @Override
        protected Map<String, Object> exec(Input in) {
            return Map.of();
        }
    }
}
