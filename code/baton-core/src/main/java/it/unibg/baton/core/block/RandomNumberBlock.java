package it.unibg.baton.core.block;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;

import it.unibg.baton.core.field.BooleanField;
import it.unibg.baton.core.field.NumericField;

public class RandomNumberBlock extends Block {

	private static final String MIN = "min";
	private static final String MAX = "max";
	private static final String INTEGER_ONLY = "integerOnly";
	private static final String RESULT = "result";

	static final BigDecimal DEFAULT_MIN = BigDecimal.valueOf(Integer.MIN_VALUE);
	static final BigDecimal DEFAULT_MAX = BigDecimal.valueOf(Integer.MAX_VALUE);
	private static final BigDecimal DEFAULT_SPAN = BigDecimal.valueOf(Integer.MAX_VALUE);

	private static final NumericField minField =
			new NumericField(MIN, "Optional minimum value (inclusive)", false);
	private static final NumericField maxField =
			new NumericField(MAX, "Optional maximum value (inclusive)", false);
	private static final BooleanField integerOnlyField =
			new BooleanField(INTEGER_ONLY, "If true, generates a whole number", false);

	private static final NumericField resultField =
			new NumericField(RESULT, "Generated random number", true);

	private final Random random;

	public RandomNumberBlock() {
		this(new Random());
	}

	// Costruttore package-private per test deterministici con seed fisso
	RandomNumberBlock(Random random) {
		super(
				"RandomNumberBlock",
				"Generates a random numeric value, optionally constrained by min and/or max bounds.",
				List.of(minField, maxField, integerOnlyField),
				List.of(resultField)
		);
		this.random = Objects.requireNonNull(random, "random must not be null");
	}

	@Override
	protected Map<String, Object> exec(Input in) {
		BigDecimal min = in.getNumeric(MIN);
		BigDecimal max = in.getNumeric(MAX);
		boolean integerOnly = Boolean.TRUE.equals(in.getBoolean(INTEGER_ONLY));

		if (min != null && max != null && min.compareTo(max) > 0) {
			throw new IllegalArgumentException(
					"min (%s) must be less than or equal to max (%s)".formatted(min, max));
		}

		BigDecimal effectiveMin = resolveMin(min, max);
		BigDecimal effectiveMax = resolveMax(min, max);

		BigDecimal result = integerOnly
				? randomInteger(effectiveMin, effectiveMax)
				: randomDecimal(effectiveMin, effectiveMax);

		return Map.of(RESULT, result);
	}

	private BigDecimal resolveMin(BigDecimal min, BigDecimal max) {
		if (min != null) {
			return min;
		}
		if (max != null && max.compareTo(DEFAULT_MIN) <= 0) {
			return max.subtract(DEFAULT_SPAN);
		}
		return DEFAULT_MIN;
	}

	private BigDecimal resolveMax(BigDecimal min, BigDecimal max) {
		if (max != null) {
			return max;
		}
		if (min != null && min.compareTo(DEFAULT_MAX) >= 0) {
			return min.add(DEFAULT_SPAN);
		}
		return DEFAULT_MAX;
	}

	private BigDecimal randomDecimal(BigDecimal min, BigDecimal max) {
		if (min.compareTo(max) == 0) {
			return min;
		}
		BigDecimal range = max.subtract(min);
		BigDecimal factor = BigDecimal.valueOf(random.nextDouble());
		BigDecimal value = min.add(range.multiply(factor, MathContext.DECIMAL128));
		return value.compareTo(max) > 0 ? max : value;
	}

	private BigDecimal randomInteger(BigDecimal min, BigDecimal max) {
		BigInteger lower = min.setScale(0, RoundingMode.CEILING).toBigIntegerExact();
		BigInteger upper = max.setScale(0, RoundingMode.FLOOR).toBigIntegerExact();

		if (lower.compareTo(upper) > 0) {
			throw new IllegalArgumentException(
					"No integer value exists between %s and %s".formatted(min, max));
		}
		if (lower.equals(upper)) {
			return new BigDecimal(lower);
		}

		BigInteger bound = upper.subtract(lower).add(BigInteger.ONE);
		BigInteger offset;
		do {
			offset = new BigInteger(bound.bitLength(), random);
		} while (offset.compareTo(bound) >= 0);

		return new BigDecimal(lower.add(offset));
	}
}