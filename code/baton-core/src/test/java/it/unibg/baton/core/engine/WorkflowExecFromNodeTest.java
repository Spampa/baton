package it.unibg.baton.core.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import it.unibg.baton.core.block.OperationalBlock;
import it.unibg.baton.core.block.TriggerBlock;
import it.unibg.baton.core.block.ValidationException;

class WorkflowExecFromNodeTest {

	// adder node without operands: running it fails validation
	private static int incomplete(Workflow wf) throws ConnectionException {
		int id = wf.addNode(new OperationalBlock());
		wf.setConstant(id, "operation", "add");
		return id;
	}

	private static int adder(Workflow wf, int n1, int n2) throws ConnectionException {
		int id = incomplete(wf);
		wf.setConstant(id, "number1", new BigDecimal(n1));
		wf.setConstant(id, "number2", new BigDecimal(n2));
		return id;
	}

	@Test
	void runsOnlyReachableNodes() throws ConnectionException, ValidationException {
		Workflow wf = new Workflow("reachable");
		int trigger = wf.addNode(new TriggerBlock());
		int first = adder(wf, 2, 3);
		int second = adder(wf, 0, 10);
		incomplete(wf); // not linked: must not run

		wf.setActivator(trigger, "start", first);
		wf.connect(first, "result", second, "number1");

		Map<Integer, Map<String, Object>> out = wf.execFromNode(trigger);
		assertEquals(Set.of(trigger, first, second), out.keySet());
		assertEquals(new BigDecimal("15"), out.get(second).get("result"));

		// the full run still includes the incomplete node
		assertThrows(ValidationException.class, wf::exec);
	}

	@Test
	void startNodeIgnoresItsActivators() throws ConnectionException, ValidationException {
		Workflow wf = new Workflow("forced-start");
		int activator = adder(wf, 1, 1);
		int start = adder(wf, 2, 3);
		wf.setActivator(activator, "missing", start);

		assertEquals(Set.of(activator), wf.exec().keySet());
		assertEquals(Set.of(start), wf.execFromNode(start).keySet());
		// the partial run leaves the workflow untouched
		assertEquals(Set.of(activator), wf.exec().keySet());
	}

	@Test
	void startNodeIgnoresActivatorThatIsAlsoItsSource() throws ConnectionException, ValidationException {
		Workflow wf = new Workflow("forced-start-source");
		int source = adder(wf, 1, 1);
		int start = adder(wf, 0, 3);
		wf.connect(source, "result", start, "number1");
		wf.setActivator(source, "missing", start);

		Map<Integer, Map<String, Object>> out = wf.execFromNode(start);
		assertEquals(new BigDecimal("5"), out.get(start).get("result"));
	}

	@Test
	void includesUpstreamDataSources() throws ConnectionException, ValidationException {
		Workflow wf = new Workflow("upstream");
		int root = adder(wf, 1, 1); // 2
		int source = adder(wf, 0, 1); // 3
		int sibling = adder(wf, 0, 5); // fed by source, not reached from start
		int start = adder(wf, 4, 4); // 8
		int last = incomplete(wf); // 11

		wf.connect(root, "result", source, "number1");
		wf.connect(source, "result", sibling, "number1");
		wf.connect(source, "result", last, "number1");
		wf.connect(start, "result", last, "number2");

		Map<Integer, Map<String, Object>> out = wf.execFromNode(start);
		assertEquals(Set.of(root, source, start, last), out.keySet());
		assertEquals(new BigDecimal("11"), out.get(last).get("result"));
	}

	@Test
	void ignoresActivatorsOutsideTheRun() throws ConnectionException, ValidationException {
		Workflow wf = new Workflow("outside-activator");
		int outside = incomplete(wf);
		int start = adder(wf, 1, 1);
		int joined = adder(wf, 2, 2);
		wf.setActivator(outside, "result", joined);
		wf.setActivator(start, "result", joined);

		assertEquals(Set.of(start, joined), wf.execFromNode(start).keySet());
	}

	@Test
	void stillSkipsInactiveBranches() throws ConnectionException, ValidationException {
		Workflow wf = new Workflow("inactive-branch");
		int start = adder(wf, 1, 1);
		int inactive = adder(wf, 2, 2);
		int downstream = adder(wf, 0, 3);
		wf.setActivator(start, "missing", inactive);
		wf.connect(inactive, "result", downstream, "number1");

		assertEquals(Set.of(start), wf.execFromNode(start).keySet());
		// involved nodes include the ones skipped at run time
		assertEquals(Set.of(start, inactive, downstream), wf.getNodesFrom(start));
	}

	@Test
	void unknownNodeThrows() {
		Workflow wf = new Workflow("unknown-node");
		assertThrows(NodeNotFoundException.class, () -> wf.execFromNode(42));
		assertThrows(NodeNotFoundException.class, () -> wf.getNodesFrom(42));
	}
}
