package it.unibg.baton.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import it.unibg.baton.core.block.BlockRegistry;
import it.unibg.baton.core.engine.ConnectionException;
import it.unibg.baton.persistence.model.Activation;
import it.unibg.baton.persistence.model.FlowChart;
import it.unibg.baton.persistence.model.Link;
import it.unibg.baton.persistence.model.NodeData;
import it.unibg.baton.persistence.model.Project;

class WorkflowAssemblerTest extends DatabaseTest {

	private final WorkflowAssembler assembler = new WorkflowAssembler(BlockRegistry.withDefaults());

	/** (2 + 3) * 4, con identificativi non consecutivi per verificare la corrispondenza. */
	private static FlowChart calculation(FlowChart fc) {
		return fc.withGraph(
				List.of(
						new NodeData(10, "OperationalBlock", 0, 0)
								.withConstant("operation", "add")
								.withConstant("number1", 2)
								.withConstant("number2", 3),
						new NodeData(20, "OperationalBlock", 200, 0)
								.withConstant("operation", "multiply")
								.withConstant("number2", "4")),
				List.of(new Link(10, "result", 20, "number1")),
				List.of());
	}

	/** trigger -> (number > 10) -> ramo then: 2 + 3, ramo else: 2 * 3. */
	private static FlowChart branches(FlowChart fc, int number) {
		return fc.withGraph(
				List.of(
						new NodeData(5, "TriggerBlock", 0, 0),
						new NodeData(10, "ConditionBlock", 100, 0)
								.withConstant("valueType", "numeric")
								.withConstant("valueType.numeric.firstValue", number)
								.withConstant("valueType.numeric.operation", ">")
								.withConstant("valueType.numeric.secondValue", 10),
						new NodeData(20, "OperationalBlock", 200, 0)
								.withConstant("operation", "add")
								.withConstant("number1", 2)
								.withConstant("number2", 3),
						new NodeData(30, "OperationalBlock", 200, 100)
								.withConstant("operation", "multiply")
								.withConstant("number1", 2)
								.withConstant("number2", 3)),
				List.of(),
				List.of(
						new Activation(5, "start", 10),
						new Activation(10, "then", 20),
						new Activation(10, "else", 30)));
	}

	private static FlowChart empty() {
		return new FlowChart(1, 1, "Test", List.of(), List.of(), List.of(), Instant.EPOCH, Instant.EPOCH);
	}

	@Test
	void assembledWorkflowRunsWithSavedIds() throws Exception {
		Map<Integer, Map<String, Object>> outputs = assembler.assemble(calculation(empty())).execute();

		assertEquals(new BigDecimal("5"), outputs.get(10).get("result"));
		assertEquals(new BigDecimal("20"), outputs.get(20).get("result"));
	}

	@Test
	void flowChartLoadedFromDatabaseRuns() throws Exception {
		Project project = new ProjectRepository(db).create("Demo", null);
		FlowChartRepository flowCharts = new FlowChartRepository(db);
		long id = flowCharts.save(calculation(flowCharts.create(project.id(), "Calc"))).id();

		FlowChart loaded = flowCharts.findById(id).orElseThrow();
		AssembledWorkflow assembled = assembler.assemble(loaded);

		assertEquals("Calc", assembled.workflow().getName());
		assertEquals(new BigDecimal("20"), assembled.execute().get(20).get("result"));
	}

	@Test
	void unknownBlockTypeIsRejected() {
		FlowChart fc = empty().withGraph(List.of(new NodeData(0, "NoSuchBlock", 0, 0)), List.of(), List.of());

		assertThrows(IllegalArgumentException.class, () -> assembler.assemble(fc));
	}

	@Test
	void constantForMissingFieldIsRejected() {
		FlowChart fc = empty().withGraph(
				List.of(new NodeData(0, "OperationalBlock", 0, 0).withConstant("noSuchField", "1")),
				List.of(), List.of());

		assertThrows(ConnectionException.class, () -> assembler.assemble(fc));
	}

	@Test
	void linkToMissingFieldIsRejected() {
		FlowChart fc = empty().withGraph(
				List.of(new NodeData(0, "OperationalBlock", 0, 0), new NodeData(1, "OperationalBlock", 0, 0)),
				List.of(new Link(0, "noSuchOutput", 1, "number1")),
				List.of());

		assertThrows(ConnectionException.class, () -> assembler.assemble(fc));
	}

	@Test
	void onlyTheActivatedBranchRuns() throws Exception {
		Map<Integer, Map<String, Object>> whenTrue = assembler.assemble(branches(empty(), 42)).execute();
		Map<Integer, Map<String, Object>> whenFalse = assembler.assemble(branches(empty(), 1)).execute();

		assertEquals(Set.of(5, 10, 20), whenTrue.keySet());
		assertEquals(new BigDecimal("5"), whenTrue.get(20).get("result"));
		assertEquals(Set.of(5, 10, 30), whenFalse.keySet());
		assertEquals(new BigDecimal("6"), whenFalse.get(30).get("result"));
	}

	@Test
	void partialRunUsesSavedIds() throws Exception {
		AssembledWorkflow assembled = assembler.assemble(branches(empty(), 1));

		// the condition is false, but starting from its "then" branch forces it
		assertEquals(Set.of(20), assembled.getNodesFrom(20));
		assertEquals(Set.of(20), assembled.executeFromNode(20).keySet());

		// skipped nodes are involved but have no outputs
		assertEquals(Set.of(10, 20, 30), assembled.getNodesFrom(10));
		assertEquals(Set.of(10, 30), assembled.executeFromNode(10).keySet());
	}

	@Test
	void partialRunFromUnknownNodeIsRejected() throws Exception {
		AssembledWorkflow assembled = assembler.assemble(branches(empty(), 1));

		assertThrows(IllegalArgumentException.class, () -> assembled.executeFromNode(99));
		assertThrows(IllegalArgumentException.class, () -> assembled.getNodesFrom(99));
	}

	@Test
	void activationsLoadedFromDatabaseAreApplied() throws Exception {
		Project project = new ProjectRepository(db).create("Demo", null);
		FlowChartRepository flowCharts = new FlowChartRepository(db);
		long id = flowCharts.save(branches(flowCharts.create(project.id(), "Branches"), 42)).id();

		FlowChart loaded = flowCharts.findById(id).orElseThrow();

		assertEquals(Set.of(5, 10, 20), assembler.assemble(loaded).execute().keySet());
	}
}
