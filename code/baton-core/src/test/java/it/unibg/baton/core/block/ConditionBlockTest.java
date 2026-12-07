package it.unibg.baton.core.block;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;

import org.junit.jupiter.api.Test;

class ConditionBlockTest {
	private final ConditionBlock block = new ConditionBlock();

	@Test
	void comparesNumbersUsingSelectedOperator() throws ValidationException {
		assertBranch(true, compare("numeric", "2", "2", "=="));
		assertBranch(true, compare("numeric", "2", "1", ">"));
		assertBranch(true, compare("numeric", "1", "2", "<"));
		assertBranch(true, compare("numeric", "2", "2", ">="));
		assertBranch(true, compare("numeric", "2", "2", "<="));
		assertBranch(true, compare("numeric", "2", "1", "<>"));
		assertBranch(false, compare("numeric", "1.0", "1", "<>"));
	}

	@Test
	void comparesStringsUsingSelectedOperator() throws ValidationException {
		assertBranch(true, compare("string", "same", "same", "equals"));
		assertBranch(true, compare("string", "baton", "bat", "greaterThan"));
		assertBranch(true, compare("string", "bat", "baton", "lessThan"));
		assertBranch(true, compare("string", "same", "same", "greaterThanOrEqual"));
		assertBranch(true, compare("string", "same", "same", "lessThanOrEqual"));
		assertBranch(true, compare("string", "first", "second", "notEquals"));
		assertBranch(false, compare("string", "same", "same", "notEquals"));
	}

	private Map<String, Object> compare(String valueType, String first, String second, String operation)
			throws ValidationException {
		return block.run(Map.of(
				"valueType", valueType,
				"valueType." + valueType + ".firstValue", first,
				"valueType." + valueType + ".secondValue", second,
				"valueType." + valueType + ".operation", operation
		));
	}

	private void assertBranch(boolean condition, Map<String, Object> outputs) {
		assertEquals(Map.of(condition ? "then" : "else", true), outputs);
	}
}
