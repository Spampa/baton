package it.unibg.baton.core.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class BlockRegistryTest {

	static class DummyBlock extends Block {
		DummyBlock() {
			super("Dummy", "Test block", List.of(), List.of());
		}

		@Override
		protected Map<String, Object> exec(Input in) {
			return Map.of();
		}
	}

	@Test
	void defaultsContainBuiltInBlocks() {
		BlockRegistry registry = BlockRegistry.withDefaults();

		assertTrue(registry.getTypes().containsAll(List.of(
				"TriggerBlock", "ConditionBlock", "FileReaderBlock", "ParserBlock", "StringManipulationBlock",
				"OperationalBlock", "RandomNumberBlock", "FileWriterBlock", "HttpBlock")));
		assertInstanceOf(OperationalBlock.class, registry.create("OperationalBlock"));
	}

	@Test
	void createReturnsNewInstanceEachTime() {
		BlockRegistry registry = BlockRegistry.withDefaults();

		assertNotSame(registry.create("TriggerBlock"), registry.create("TriggerBlock"));
	}

	@Test
	void typeOfIsInverseOfCreate() {
		BlockRegistry registry = BlockRegistry.withDefaults();

		for (String type : registry.getTypes()) {
			assertEquals(type, registry.typeOf(registry.create(type)));
		}
	}

	@Test
	void customBlockCanBeRegistered() {
		BlockRegistry registry = new BlockRegistry().register(DummyBlock.class, DummyBlock::new);

		assertInstanceOf(DummyBlock.class, registry.create("DummyBlock"));
		assertEquals("DummyBlock", registry.typeOf(new DummyBlock()));
	}

	@Test
	void unknownTypeIsRejected() {
		BlockRegistry registry = BlockRegistry.withDefaults();

		assertThrows(IllegalArgumentException.class, () -> registry.create("NoSuchBlock"));
		assertThrows(IllegalArgumentException.class, () -> registry.typeOf(new DummyBlock()));
	}

	@Test
	void duplicateRegistrationIsRejected() {
		BlockRegistry registry = new BlockRegistry().register(DummyBlock.class, DummyBlock::new);

		assertThrows(IllegalArgumentException.class, () -> registry.register(DummyBlock.class, DummyBlock::new));
	}

	@Test
	void typesAreReadOnly() {
		BlockRegistry registry = BlockRegistry.withDefaults();

		assertThrows(UnsupportedOperationException.class, () -> registry.getTypes().clear());
	}
}
