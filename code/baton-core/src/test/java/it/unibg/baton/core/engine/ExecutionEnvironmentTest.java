package it.unibg.baton.core.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.util.Map;

import org.junit.jupiter.api.Test;

import it.unibg.baton.core.block.OperationalBlock;
import it.unibg.baton.core.block.ValidationException;

class ExecutionEnvironmentTest {

	@Test
	void serialSumFromWorkflow() throws ConnectionException, ValidationException {
		Workflow wf = new Workflow("serial-sum");

		int first = wf.addNode(new OperationalBlock());
		int second = wf.addNode(new OperationalBlock());

		// first: 2 + 3 = 5
		wf.setConstant(first, "operation", "add"); // forced value
		wf.setConstant(first, "number1", new BigDecimal(2));
		wf.setConstant(first, "number2", new BigDecimal(3));

		// second: first.result + 10 = 15
		wf.setConstant(second, "operation", "add"); // forced value
		wf.connect(first, "result", second, "number1");
		wf.setConstant(second, "number2", new BigDecimal(10));

		Map<Integer, Map<String, Object>> out = wf.exec();
		assertEquals(new BigDecimal("5"), out.get(first).get("result"));
		assertEquals(new BigDecimal("15"), out.get(second).get("result"));
	}

	@Test
	void unknownNodeThrows() {
		Workflow wf = new Workflow("unknown-node");
		int first = wf.addNode(new OperationalBlock());

		NodeNotFoundException e = assertThrows(NodeNotFoundException.class,
				() -> wf.connect(first, "result", 42, "number1"));
		assertEquals("No node with id 42 in this workflow", e.getMessage());

		assertThrows(NodeNotFoundException.class,
				() -> wf.setConstant(42, "number1", BigDecimal.ONE));
	}
}
