package it.unibg.baton.core.block;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.util.Map;

import org.junit.jupiter.api.Test;

import it.unibg.baton.core.engine.ConnectionException;
import it.unibg.baton.core.engine.Workflow;

class ParserBlockTest {
	private final ParserBlock block = new ParserBlock();

	@Test
	void convertsTextToNumber() throws ValidationException {
		assertEquals(Map.of("number", new BigDecimal("42")), parse("42"));
		assertEquals(Map.of("number", new BigDecimal("-3.14")), parse(" -3.14 "));
	}

	@Test
	void producesNothingWhenTextIsNotANumber() throws ValidationException {
		assertEquals(Map.of(), parse("hello"));
		assertEquals(Map.of(), parse("12 euro"));
		assertEquals(Map.of(), parse("3,14"));
	}

	@Test
	void producesNothingWhenTextIsMissing() throws ValidationException {
		assertEquals(Map.of(), parse(""));
		assertEquals(Map.of(), block.run(Map.of()));
	}

	@Test
	void conditionCanCheckWhetherParsingSucceeded() throws ConnectionException, ValidationException {
		assertEquals(Map.of("then", true), parseThenCheck("42"));
		assertEquals(Map.of("else", true), parseThenCheck("hello"));
	}

	private Map<String, Object> parseThenCheck(String value) throws ConnectionException, ValidationException {
		Workflow workflow = new Workflow("parse then check");
		int parser = workflow.addNode(block);
		int condition = workflow.addNode(new ConditionBlock());
		workflow.setConstant(parser, "value", value);
		workflow.setConstant(condition, "valueType", "exists");
		workflow.connect(parser, "number", condition, "valueType.exists.value");
		return workflow.exec().get(condition);
	}

	private Map<String, Object> parse(String value) throws ValidationException {
		return block.run(Map.of("value", value));
	}
}
