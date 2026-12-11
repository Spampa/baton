package it.unibg.baton.core.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.Map;

import org.junit.jupiter.api.Test;

import it.unibg.baton.core.block.OperationalBlock;
import it.unibg.baton.core.block.TriggerBlock;
import it.unibg.baton.core.block.ValidationException;

class ExecutionEnvironmentTest {

	@Test
	void serialSumFromWorkflow() throws ConnectionException, ValidationException {
		Workflow wf = new Workflow("serial-sum");

		int trigger = wf.addNode(new TriggerBlock());
		int first = wf.addNode(new OperationalBlock());
		int second = wf.addNode(new OperationalBlock());

		wf.setActivator(trigger, "start", first);

		// first: 2 + 3 = 5
		wf.setConstant(first, "operation", "add"); // forced value
		wf.setConstant(first, "number1", new BigDecimal(2));
		wf.setConstant(first, "number2", new BigDecimal(3));

		// second: first.result + 10 = 15
		wf.setConstant(second, "operation", "add"); // forced value
		wf.connect(first, "result", second, "number1");
		wf.setConstant(second, "number2", new BigDecimal(10));

		Map<Integer, Map<String, Object>> out = wf.exec();
		assertEquals(true, out.get(trigger).get("start"));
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

	@Test
	void duplicateActivatorThrows() throws ConnectionException {
		Workflow wf = new Workflow("duplicate-activator");
		int activator = wf.addNode(new OperationalBlock());
		int target = wf.addNode(new OperationalBlock());

		wf.setActivator(activator, "true", target);

		ConnectionException e = assertThrows(ConnectionException.class,
				() -> wf.setActivator(activator, "false", target));
		assertTrue(e.getMessage().contains("already activated"));
	}

	@Test
	void activatorRunsOnlyMatchingExit() throws ConnectionException, ValidationException {
		Workflow wf = new Workflow("activators");

		int activator = wf.addNode(new OperationalBlock());
		wf.setConstant(activator, "operation", "add");
		wf.setConstant(activator, "number1", new BigDecimal(1));
		wf.setConstant(activator, "number2", new BigDecimal(1));

		// activator exposes "result": runs
		int active = wf.addNode(new OperationalBlock());
		wf.setConstant(active, "operation", "add");
		wf.setConstant(active, "number1", new BigDecimal(2));
		wf.setConstant(active, "number2", new BigDecimal(3));
		wf.setActivator(activator, "result", active);

		// activator does not expose "missing": skipped
		int inactive = wf.addNode(new OperationalBlock());
		wf.setConstant(inactive, "operation", "add");
		wf.setConstant(inactive, "number1", new BigDecimal(2));
		wf.setConstant(inactive, "number2", new BigDecimal(3));
		wf.setActivator(activator, "missing", inactive);

		// depends on a skipped node: skipped too
		int downstream = wf.addNode(new OperationalBlock());
		wf.setConstant(downstream, "operation", "add");
		wf.connect(inactive, "result", downstream, "number1");
		wf.setConstant(downstream, "number2", new BigDecimal(10));

		Map<Integer, Map<String, Object>> out = wf.exec();
		assertEquals(new BigDecimal("5"), out.get(active).get("result"));
		assertFalse(out.containsKey(inactive));
		assertFalse(out.containsKey(downstream));
	}
}
