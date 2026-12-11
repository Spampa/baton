package it.unibg.baton.core.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Random;

import org.junit.jupiter.api.Test;

class RandomNumberBlockTest {

	@Test
	void exposesExpectedMetadataAndPorts() {
		RandomNumberBlock block = new RandomNumberBlock();

		assertEquals("RandomNumberBlock", block.getName());
		assertFalse(block.getDescription().isBlank());
		assertTrue(block.input("min"));
		assertTrue(block.input("max"));
		assertTrue(block.input("integerOnly"));
		assertTrue(block.output("result"));
		assertFalse(block.input("unknown"));
		assertFalse(block.output("unknown"));
	}

	@Test
	void constructorRejectsNullRandom() {
		assertThrows(NullPointerException.class, () -> new RandomNumberBlock(null));
	}

	@Test
	void generatesDecimalWithinRangeWhenIntegerOnlyOmitted() throws ValidationException {
		RandomNumberBlock block = new RandomNumberBlock(new Random(42L));
		BigDecimal min = new BigDecimal("-10.5");
		BigDecimal max = new BigDecimal("25.75");

		for (int i = 0; i < 100; i++) {
			Map<String, Object> out = block.run(Map.of("min", min, "max", max));
			BigDecimal result = assertInstanceOf(BigDecimal.class, out.get("result"));

			assertTrue(result.compareTo(min) >= 0, "result should be >= min: " + result);
			assertTrue(result.compareTo(max) <= 0, "result should be <= max: " + result);
		}
	}

	@Test
	void generatesDeterministicSequenceWithSameSeed() throws ValidationException {
		RandomNumberBlock first = new RandomNumberBlock(new Random(12345L));
		RandomNumberBlock second = new RandomNumberBlock(new Random(12345L));
		Map<String, Object> inputs = Map.of(
				"min", new BigDecimal("1"),
				"max", new BigDecimal("100"),
				"integerOnly", false
		);

		assertEquals(first.run(inputs), second.run(inputs));
	}

	@Test
	void returnsExactValueWhenMinEqualsMax() throws ValidationException {
		RandomNumberBlock block = new RandomNumberBlock(new Random(1L));
		BigDecimal exactDecimal = new BigDecimal("3.14");
		BigDecimal exactInteger = new BigDecimal("7");

		Map<String, Object> decimalOut = block.run(Map.of(
				"min", exactDecimal,
				"max", exactDecimal
		));
		Map<String, Object> integerOut = block.run(Map.of(
				"min", exactInteger,
				"max", exactInteger,
				"integerOnly", true
		));

		assertEquals(0, exactDecimal.compareTo((BigDecimal) decimalOut.get("result")));
		assertEquals(0, exactInteger.compareTo((BigDecimal) integerOut.get("result")));
	}

	@Test
	void generatesWholeNumbersWithinRangeWhenIntegerOnlyTrue() throws ValidationException {
		RandomNumberBlock block = new RandomNumberBlock(new Random(99L));
		BigDecimal min = new BigDecimal("-5");
		BigDecimal max = new BigDecimal("5");

		for (int i = 0; i < 100; i++) {
			Map<String, Object> out = block.run(Map.of(
					"min", min,
					"max", max,
					"integerOnly", true
			));
			BigDecimal result = assertInstanceOf(BigDecimal.class, out.get("result"));

			assertTrue(result.compareTo(min) >= 0);
			assertTrue(result.compareTo(max) <= 0);
			assertEquals(0, result.remainder(BigDecimal.ONE).compareTo(BigDecimal.ZERO));
		}
	}

	@Test
	void integerOnlyRespectsDecimalBounds() throws ValidationException {
		RandomNumberBlock block = new RandomNumberBlock(new Random(7L));

		Map<String, Object> singleOut = block.run(Map.of(
				"min", new BigDecimal("1.2"),
				"max", new BigDecimal("2.9"),
				"integerOnly", true
		));
		assertEquals(0, new BigDecimal("2").compareTo((BigDecimal) singleOut.get("result")));

		BigDecimal min = new BigDecimal("-4.8");
		BigDecimal max = new BigDecimal("-1.2");
		for (int i = 0; i < 50; i++) {
			Map<String, Object> out = block.run(Map.of(
					"min", min,
					"max", max,
					"integerOnly", true
			));
			BigDecimal result = (BigDecimal) out.get("result");
			assertTrue(result.compareTo(new BigDecimal("-4")) >= 0);
			assertTrue(result.compareTo(new BigDecimal("-2")) <= 0);
			assertEquals(0, result.remainder(BigDecimal.ONE).compareTo(BigDecimal.ZERO));
		}
	}

	@Test
	void integerOnlySupportsVeryLargeRangesWithoutOverflow() throws ValidationException {
		RandomNumberBlock block = new RandomNumberBlock(new Random(2026L));
		BigDecimal min = new BigDecimal("100000000000000000000000000000");
		BigDecimal max = new BigDecimal("200000000000000000000000000000");

		Map<String, Object> out = block.run(Map.of(
				"min", min,
				"max", max,
				"integerOnly", true
		));
		BigDecimal result = assertInstanceOf(BigDecimal.class, out.get("result"));

		assertTrue(result.compareTo(min) >= 0);
		assertTrue(result.compareTo(max) <= 0);
		assertEquals(0, result.remainder(BigDecimal.ONE).compareTo(BigDecimal.ZERO));
	}

	@Test
	void throwsWhenMinGreaterThanMax() {
		RandomNumberBlock block = new RandomNumberBlock(new Random(1L));

		assertThrows(IllegalArgumentException.class, () -> block.run(Map.of(
				"min", new BigDecimal("10"),
				"max", new BigDecimal("5")
		)));
		assertThrows(IllegalArgumentException.class, () -> block.run(Map.of(
				"min", new BigDecimal("10"),
				"max", new BigDecimal("5"),
				"integerOnly", true
		)));
	}

	@Test
	void throwsWhenIntegerOnlyAndNoIntegerExistsInRange() {
		RandomNumberBlock block = new RandomNumberBlock(new Random(1L));

		assertThrows(IllegalArgumentException.class, () -> block.run(Map.of(
				"min", new BigDecimal("1.2"),
				"max", new BigDecimal("1.8"),
				"integerOnly", true
		)));
	}

	@Test
	void throwsValidationExceptionWhenRequiredInputsAreMissing() {
		RandomNumberBlock block = new RandomNumberBlock(new Random(1L));

		assertThrows(ValidationException.class, () -> block.run(Map.of("min", BigDecimal.ONE)));
		assertThrows(ValidationException.class, () -> block.run(Map.of("max", BigDecimal.TEN)));
		assertThrows(ValidationException.class, () -> block.run(Map.of()));
	}
}