package it.unibg.baton.core.engine;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.Map;

import org.junit.jupiter.api.Test;

import it.unibg.baton.core.block.OperationalBlock;
import it.unibg.baton.core.block.ValidationException;

class WorkflowDisconnectTest {

	// adder node with the operation already selected
	private static int adder(Workflow wf) throws ConnectionException {
		int id = wf.addNode(new OperationalBlock());
		wf.setConstant(id, "operation", "add");
		return id;
	}

	private static int adder(Workflow wf, int n1, int n2) throws ConnectionException {
		int id = adder(wf);
		wf.setConstant(id, "number1", new BigDecimal(n1));
		wf.setConstant(id, "number2", new BigDecimal(n2));
		return id;
	}

	// node always skipped: its activator never exposes the "missing" exit
	private static int skippedAdder(Workflow wf, int activator) throws ConnectionException {
		int id = adder(wf, 0, 0);
		wf.setActivator(activator, "missing", id);
		return id;
	}

	@Test
	void disconnectSingleFieldKeepsOtherLinks() throws ConnectionException, ValidationException {
		Workflow wf = new Workflow("disconnect-field");
		int first = adder(wf, 2, 3); // 5
		int second = adder(wf);

		wf.connect(first, "result", second, "number1");
		wf.connect(first, "result", second, "number2");

		wf.disconnect(first, "result", second, "number1");
		wf.setConstant(second, "number1", new BigDecimal(100));

		Map<Integer, Map<String, Object>> out = wf.exec();
		assertEquals(new BigDecimal("105"), out.get(second).get("result"));
	}

	@Test
	void disconnectLastFieldRemovesDependency() throws ConnectionException, ValidationException {
		Workflow wf = new Workflow("disconnect-dependency");
		int activator = adder(wf, 1, 1);
		int skipped = skippedAdder(wf, activator);
		int target = adder(wf, 2, 3);

		wf.connect(skipped, "result", target, "number1");
		wf.disconnect(skipped, "result", target, "number1");

		// if the empty link map were left behind, target would be skipped with its source
		Map<Integer, Map<String, Object>> out = wf.exec();
		assertFalse(out.containsKey(skipped));
		assertEquals(new BigDecimal("5"), out.get(target).get("result"));
	}

	@Test
	void disconnectUnlinkedFieldThrows() throws ConnectionException {
		Workflow wf = new Workflow("disconnect-unlinked");
		int first = adder(wf, 1, 1);
		int other = adder(wf, 1, 1);
		int second = adder(wf);

		ConnectionException e = assertThrows(ConnectionException.class,
				() -> wf.disconnect(first, "result", second, "number1"));
		assertTrue(e.getMessage().startsWith("Failed to disconnect the input field: number1"));
		assertTrue(e.getMessage().contains("not linked"));

		// linked, but from a different source
		wf.connect(other, "result", second, "number1");
		assertThrows(ConnectionException.class,
				() -> wf.disconnect(first, "result", second, "number1"));

		// already removed
		wf.disconnect(other, "result", second, "number1");
		assertThrows(ConnectionException.class,
				() -> wf.disconnect(other, "result", second, "number1"));
	}

	@Test
	void disconnectUnknownNodeThrows() {
		Workflow wf = new Workflow("disconnect-unknown");
		int first = wf.addNode(new OperationalBlock());

		assertThrows(NodeNotFoundException.class,
				() -> wf.disconnect(first, "result", 42, "number1"));
		assertThrows(NodeNotFoundException.class,
				() -> wf.disconnect(42, "result", first, "number1"));
		assertThrows(NodeNotFoundException.class, () -> wf.disconnect(first, 42));
		assertThrows(NodeNotFoundException.class, () -> wf.disconnect(42, first));
	}

	@Test
	void disconnectNodesRemovesLinksAndActivation() throws ConnectionException, ValidationException {
		Workflow wf = new Workflow("disconnect-nodes");
		int activator = adder(wf, 1, 1);
		int source = skippedAdder(wf, activator);
		int target = adder(wf, 2, 3);

		wf.connect(source, "result", target, "number1");
		wf.connect(source, "result", target, "number2");
		wf.setActivator(source, "result", target);

		wf.disconnect(source, target);

		Map<Integer, Map<String, Object>> out = wf.exec();
		assertEquals(new BigDecimal("5"), out.get(target).get("result"));

		// activation slot is free again
		assertDoesNotThrow(() -> wf.setActivator(source, "result", target));
	}

	@Test
	void disconnectNodesWithoutLinksIsNoop() throws ConnectionException, ValidationException {
		Workflow wf = new Workflow("disconnect-noop");
		int first = adder(wf, 1, 1);
		int second = adder(wf, 2, 3);

		assertDoesNotThrow(() -> wf.disconnect(first, second));

		Map<Integer, Map<String, Object>> out = wf.exec();
		assertEquals(new BigDecimal("2"), out.get(first).get("result"));
		assertEquals(new BigDecimal("5"), out.get(second).get("result"));
	}

	@Test
	void disconnectNodesKeepsLinksFromOtherSources() throws ConnectionException, ValidationException {
		Workflow wf = new Workflow("disconnect-other-sources");
		int first = adder(wf, 1, 1); // 2
		int second = adder(wf, 2, 3); // 5
		int target = adder(wf);

		wf.connect(first, "result", target, "number1");
		wf.connect(second, "result", target, "number2");

		wf.disconnect(first, target);
		wf.setConstant(target, "number1", new BigDecimal(10));

		Map<Integer, Map<String, Object>> out = wf.exec();
		assertEquals(new BigDecimal("15"), out.get(target).get("result"));
	}

	@Test
	void removeNodeDropsIncomingAndOutgoingLinks() throws ConnectionException, ValidationException {
		Workflow wf = new Workflow("remove-node");
		int upstream = adder(wf, 1, 1);
		int removed = adder(wf);
		int linked = adder(wf);
		int activated = adder(wf, 2, 3);

		wf.connect(upstream, "result", removed, "number1");
		wf.connect(upstream, "result", removed, "number2");
		wf.connect(removed, "result", linked, "number1");
		wf.setConstant(linked, "number2", new BigDecimal(10));
		wf.setActivator(removed, "result", activated);

		wf.removeNode(removed);
		wf.setConstant(linked, "number1", new BigDecimal(5));

		Map<Integer, Map<String, Object>> out = wf.exec();
		assertFalse(out.containsKey(removed));
		assertEquals(new BigDecimal("2"), out.get(upstream).get("result"));
		assertEquals(new BigDecimal("15"), out.get(linked).get("result"));
		assertEquals(new BigDecimal("5"), out.get(activated).get("result"));
	}

	@Test
	void removedNodeIsNotFound() throws ConnectionException {
		Workflow wf = new Workflow("removed-node");
		int removed = adder(wf, 1, 1);
		int other = adder(wf, 1, 1);

		wf.removeNode(removed);

		assertThrows(NodeNotFoundException.class, () -> wf.removeNode(removed));
		assertThrows(NodeNotFoundException.class,
				() -> wf.setConstant(removed, "number1", BigDecimal.ONE));
		assertThrows(NodeNotFoundException.class,
				() -> wf.connect(removed, "result", other, "number1"));
	}

	@Test
	void removedIdIsNotReused() {
		Workflow wf = new Workflow("removed-id");
		int first = wf.addNode(new OperationalBlock());
		int second = wf.addNode(new OperationalBlock());

		wf.removeNode(second);
		int third = wf.addNode(new OperationalBlock());

		assertNotEquals(second, third);
		assertNotEquals(first, third);
		assertTrue(third > second);
	}
}
