package it.unibg.baton.core.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import it.unibg.baton.core.engine.ConnectionException;
import it.unibg.baton.core.engine.Workflow;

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

	@Test
	void existsTakesThenBranchForAnyPresentValue() throws ValidationException {
		assertBranch(true, exists("text"));
		assertBranch(true, exists(BigDecimal.ZERO));
		assertBranch(true, exists(false));
	}

	@Test
	void existsTakesElseBranchWhenValueIsMissing() throws ValidationException {
		assertBranch(false, exists(null));
		assertBranch(false, exists(""));
		assertBranch(false, block.run(Map.of("valueType", "exists")));
	}

	@Test
	void comparisonsStillRequireBothValues() {
		for (String valueType : new String[] {"numeric", "string"}) {
			assertThrows(ValidationException.class, () -> block.run(Map.of(
					"valueType", valueType,
					"valueType." + valueType + ".firstValue", "1",
					"valueType." + valueType + ".operation", "numeric".equals(valueType) ? "==" : "equals"
			)));
		}
	}

	@Test
	void existsBranchesOnFileReaderContent(@TempDir Path dir)
			throws IOException, ConnectionException, ValidationException {
		assertBranch(true, readThenCheck(Files.writeString(dir.resolve("full.txt"), "content")));
		assertBranch(false, readThenCheck(Files.writeString(dir.resolve("empty.txt"), "")));
	}

	private Map<String, Object> readThenCheck(Path file) throws ConnectionException, ValidationException {
		Workflow workflow = new Workflow("read then check");
		int reader = workflow.addNode(new FileReaderBlock());
		int condition = workflow.addNode(block);
		workflow.setConstant(reader, "path", file.toString());
		workflow.setConstant(condition, "valueType", "exists");
		workflow.connect(reader, "content", condition, "valueType.exists.value");
		return workflow.exec().get(condition);
	}

	private Map<String, Object> exists(Object value) throws ValidationException {
		Map<String, Object> values = new HashMap<>();
		values.put("valueType", "exists");
		values.put("valueType.exists.value", value);
		return block.run(values);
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
