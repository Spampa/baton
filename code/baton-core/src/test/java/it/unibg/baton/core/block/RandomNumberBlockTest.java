package it.unibg.baton.core.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;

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

		assertFalse(block.getInputPort().getIndex().get("min").isRequired());
		assertFalse(block.getInputPort().getIndex().get("max").isRequired());
		assertFalse(block.getInputPort().getIndex().get("integerOnly").isRequired());
		assertTrue(block.getOutputPort().getIndex().get("result").isRequired());
	}

	@Test
	void constructorRejectsNullRandom() {
		assertThrows(NullPointerException.class, () -> new RandomNumberBlock(null));
	}

	@Test
	void generatesRandomDecimalWhenNoBoundsProvided() throws ValidationException {
		RandomNumberBlock block = new RandomNumberBlock(new Random(42L));
		Set<BigDecimal> generated = new HashSet<>();

		for (int i = 0; i < 50; i++) {
			Map<String, Object> out = block.run(Map.of());
			BigDecimal result = assertInstanceOf(BigDecimal.class, out.get("result"));
			assertTrue(result.compareTo(RandomNumberBlock.DEFAULT_MIN) >= 0);
			assertTrue(result.compareTo(RandomNumberBlock.DEFAULT_MAX) <= 0);
			generated.add(result);
		}

		assertTrue(generated.size() > 1, "consecutive unbounded runs should produce varying values");
	}

	@Test
	void generatesWholeNumberWhenNoBoundsProvidedAndIntegerOnlyTrue() throws ValidationException {
		RandomNumberBlock block = new RandomNumberBlock(new Random(42L));

		for (int i = 0; i < 50; i++) {
			Map<String, Object> out = block.run(Map.of("integerOnly", true));
			BigDecimal result = assertInstanceOf(BigDecimal.class, out.get("result"));
			assertTrue(result.compareTo(RandomNumberBlock.DEFAULT_MIN) >= 0);
			assertTrue(result.compareTo(RandomNumberBlock.DEFAULT_MAX) <= 0);
			assertEquals(0, result.remainder(BigDecimal.ONE).compareTo(BigDecimal.ZERO));
		}
	}

	@Test
	void generatesNumberRespectingOnlyMinBound() throws ValidationException {
		RandomNumberBlock block = new RandomNumberBlock(new Random(10L));
		BigDecimal min = new BigDecimal("100.5");

		for (int i = 0; i < 50; i++) {
			BigDecimal decimalResult = assertInstanceOf(
					BigDecimal.class,
					block.run(Map.of("min", min)).get("result")
			);
			assertTrue(decimalResult.compareTo(min) >= 0, "result should be >= min: " + decimalResult);

			BigDecimal intResult = assertInstanceOf(
					BigDecimal.class,
					block.run(Map.of("min", min, "integerOnly", true)).get("result")
			);
			assertTrue(intResult.compareTo(min) >= 0, "integer result should be >= min: " + intResult);
			assertEquals(0, intResult.remainder(BigDecimal.ONE).compareTo(BigDecimal.ZERO));
		}

		// Anche con min oltre DEFAULT_MAX non fallisce e rispetta il vincolo
		BigDecimal hugeMin = new BigDecimal("100000000000000000000");
		BigDecimal hugeDecimal = assertInstanceOf(
				BigDecimal.class,
				block.run(Map.of("min", hugeMin)).get("result")
		);
		BigDecimal hugeInt = assertInstanceOf(
				BigDecimal.class,
				block.run(Map.of("min", hugeMin, "integerOnly", true)).get("result")
		);
		assertTrue(hugeDecimal.compareTo(hugeMin) >= 0);
		assertTrue(hugeInt.compareTo(hugeMin) >= 0);
		assertEquals(0, hugeInt.remainder(BigDecimal.ONE).compareTo(BigDecimal.ZERO));
	}

	@Test
	void generatesNumberRespectingOnlyMaxBound() throws ValidationException {
		RandomNumberBlock block = new RandomNumberBlock(new Random(20L));
		BigDecimal max = new BigDecimal("-50.25");

		for (int i = 0; i < 50; i++) {
			BigDecimal decimalResult = assertInstanceOf(
					BigDecimal.class,
					block.run(Map.of("max", max)).get("result")
			);
			assertTrue(decimalResult.compareTo(max) <= 0, "result should be <= max: " + decimalResult);

			BigDecimal intResult = assertInstanceOf(
					BigDecimal.class,
					block.run(Map.of("max", max, "integerOnly", true)).get("result")
			);
			assertTrue(intResult.compareTo(max) <= 0, "integer result should be <= max: " + intResult);
			assertEquals(0, intResult.remainder(BigDecimal.ONE).compareTo(BigDecimal.ZERO));
		}

		// Anche con max inferiore a DEFAULT_MIN non fallisce e rispetta il vincolo
		BigDecimal tinyMax = new BigDecimal("-100000000000000000000");
		BigDecimal tinyDecimal = assertInstanceOf(
				BigDecimal.class,
				block.run(Map.of("max", tinyMax)).get("result")
		);
		BigDecimal tinyInt = assertInstanceOf(
				BigDecimal.class,
				block.run(Map.of("max", tinyMax, "integerOnly", true)).get("result")
		);
		assertTrue(tinyDecimal.compareTo(tinyMax) <= 0);
		assertTrue(tinyInt.compareTo(tinyMax) <= 0);
		assertEquals(0, tinyInt.remainder(BigDecimal.ONE).compareTo(BigDecimal.ZERO));
	}

	@Test
	void treatsNullAndEmptyBoundsAsOmitted() throws ValidationException {
		RandomNumberBlock block = new RandomNumberBlock(new Random(5L));

		Map<String, Object> nullInputs = new HashMap<>();
		nullInputs.put("min", null);
		nullInputs.put("max", null);
		nullInputs.put("integerOnly", null);

		assertInstanceOf(BigDecimal.class, block.run(nullInputs).get("result"));
		assertInstanceOf(BigDecimal.class, block.run(Map.of("min", "", "max", "")).get("result"));
	}

	@Test
	void generatesDecimalWithinRangeWhenBothBoundsProvided() throws ValidationException {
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

		assertEquals(first.run(Map.of()), second.run(Map.of()));

		Map<String, Object> boundedInputs = Map.of(
				"min", new BigDecimal("1"),
				"max", new BigDecimal("100"),
				"integerOnly", false
		);
		assertEquals(first.run(boundedInputs), second.run(boundedInputs));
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
	void throwsValidationExceptionWhenOptionalInputsAreInvalid() {
		RandomNumberBlock block = new RandomNumberBlock(new Random(1L));

		assertThrows(ValidationException.class, () -> block.run(Map.of("min", "not-a-number")));
		assertThrows(ValidationException.class, () -> block.run(Map.of("max", "not-a-number")));
	}
}