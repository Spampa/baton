package it.unibg.baton.core.block;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Implementazione di {@link BlockFactory} basata su un registro tipo &rarr; costruttore.
 *
 * <p>Il tipo di un blocco è il nome semplice della sua classe (es. {@code OperationalBlock}).
 * Aggiungere un nuovo blocco significa scrivere la classe e registrarla, senza toccare il
 * motore (RNF-03):</p>
 *
 * <pre>{@code
 * BlockRegistry registry = BlockRegistry.withDefaults()
 *         .register(MyBlock.class, MyBlock::new);
 * }</pre>
 */
public class BlockRegistry implements BlockFactory {
	private final Map<String, Supplier<? extends Block>> suppliers = new LinkedHashMap<>();
	private final Map<Class<? extends Block>, String> types = new HashMap<>();

	/** Registro con tutti i blocchi forniti da Baton. */
	public static BlockRegistry withDefaults() {
		return new BlockRegistry()
				.register(TriggerBlock.class, TriggerBlock::new)
				.register(ConditionBlock.class, ConditionBlock::new)
				.register(FileReaderBlock.class, FileReaderBlock::new)
				.register(ParserBlock.class, ParserBlock::new)
				.register(StringManipulationBlock.class, StringManipulationBlock::new)
				.register(OperationalBlock.class, OperationalBlock::new)
				.register(RandomNumberBlock.class, RandomNumberBlock::new)
				.register(FileWriterBlock.class, FileWriterBlock::new)
				.register(HttpBlock.class, HttpBlock::new);
	}

	/**
	 * Registra un blocco con tipo uguale al nome semplice della classe.
	 *
	 * @throws IllegalArgumentException se il tipo è già registrato
	 */
	public <T extends Block> BlockRegistry register(Class<T> blockClass, Supplier<T> supplier) {
		Objects.requireNonNull(blockClass, "blockClass must not be null");
		Objects.requireNonNull(supplier, "supplier must not be null");

		String type = blockClass.getSimpleName();
		if (suppliers.containsKey(type)) {
			throw new IllegalArgumentException("Block type '%s' is already registered".formatted(type));
		}
		suppliers.put(type, supplier);
		types.put(blockClass, type);
		return this;
	}

	@Override
	public Block create(String type) {
		Supplier<? extends Block> supplier = suppliers.get(type);
		if (supplier == null) {
			throw new IllegalArgumentException("Unknown block type '%s'".formatted(type));
		}

		Block block = supplier.get();
		if (block == null) {
			throw new IllegalStateException("Supplier for block type '%s' returned null".formatted(type));
		}
		return block;
	}

	@Override
	public String typeOf(Block block) {
		Objects.requireNonNull(block, "block must not be null");

		String type = types.get(block.getClass());
		if (type == null) {
			throw new IllegalArgumentException(
					"Block class '%s' is not registered".formatted(block.getClass().getName()));
		}
		return type;
	}

	@Override
	public Set<String> getTypes() {
		return Collections.unmodifiableSet(suppliers.keySet());
	}
}
