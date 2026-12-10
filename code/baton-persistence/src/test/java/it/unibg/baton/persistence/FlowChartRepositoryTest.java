package it.unibg.baton.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import it.unibg.baton.persistence.model.Activation;
import it.unibg.baton.persistence.model.FlowChart;
import it.unibg.baton.persistence.model.Link;
import it.unibg.baton.persistence.model.NodeData;
import it.unibg.baton.persistence.model.Project;

class FlowChartRepositoryTest extends DatabaseTest {

	private ProjectRepository projects;
	private FlowChartRepository flowCharts;
	private Project project;

	@BeforeEach
	void setUp() {
		projects = new ProjectRepository(db);
		flowCharts = new FlowChartRepository(db);
		project = projects.create("Demo", null);
	}

	static FlowChart withSampleGraph(FlowChart fc) {
		Map<String, Object> constants = new LinkedHashMap<>();
		constants.put("operation", "concatenate");
		constants.put("string1", "Hello ");
		constants.put("number", new BigDecimal("1E+3"));
		constants.put("flag", true);

		List<NodeData> nodes = List.of(
				new NodeData(0, "TriggerBlock", 10, 20),
				new NodeData(3, "StringManipulationBlock", "Greeting", "Builds the greeting", 150.5, 80, constants),
				new NodeData(7, "FileWriterBlock", 300, 80).withConstant("filePath", "out.txt"));
		List<Link> links = List.of(new Link(3, "result", 7, "ContentToWrite"));
		List<Activation> activations = List.of(new Activation(0, "then", 3));

		return fc.withGraph(nodes, links, activations);
	}

	@Test
	void createdFlowChartIsEmpty() {
		FlowChart created = flowCharts.create(project.id(), "Main");

		assertTrue(created.id() > 0);
		assertTrue(created.nodes().isEmpty());
		assertEquals(created, flowCharts.findById(created.id()).orElseThrow());
	}

	@Test
	void createInMissingProjectFails() {
		assertThrows(PersistenceException.class, () -> flowCharts.create(999, "Main"));
	}

	@Test
	void namesAreUniqueOnlyInsideAProject() {
		Project other = projects.create("Other", null);
		flowCharts.create(project.id(), "Main");

		assertThrows(DuplicateNameException.class, () -> flowCharts.create(project.id(), "MAIN"));
		flowCharts.create(other.id(), "Main");
	}

	@Test
	void savedGraphIsLoadedUnchanged() {
		FlowChart expected = withSampleGraph(flowCharts.create(project.id(), "Main"));

		FlowChart saved = flowCharts.save(expected);
		FlowChart loaded = flowCharts.findById(expected.id()).orElseThrow();

		assertEquals(saved, loaded);
		assertEquals(expected.nodes(), loaded.nodes());
		assertEquals(expected.links(), loaded.links());
		assertEquals(expected.activations(), loaded.activations());
	}

	@Test
	void constantTypesSurviveRoundTrip() {
		FlowChart saved = flowCharts.save(withSampleGraph(flowCharts.create(project.id(), "Main")));
		Map<String, Object> constants = saved.node(3).orElseThrow().constants();

		assertEquals("Hello ", constants.get("string1"));
		assertEquals(new BigDecimal("1E+3"), constants.get("number")); // stessa scala
		assertEquals(Boolean.TRUE, constants.get("flag"));
		assertEquals(List.of("operation", "string1", "number", "flag"), List.copyOf(constants.keySet()));
	}

	@Test
	void saveReplacesPreviousGraph() {
		FlowChart first = flowCharts.save(withSampleGraph(flowCharts.create(project.id(), "Main")));

		FlowChart second = flowCharts.save(first.withGraph(
				List.of(new NodeData(0, "TriggerBlock", 0, 0)), List.of(), List.of()));

		assertEquals(1, second.nodes().size());
		assertTrue(second.links().isEmpty());
		assertTrue(second.activations().isEmpty());
		assertEquals(0, countRows("node_constant"));
	}

	@Test
	void saveRenamesFlowChartAndTouchesProject() {
		FlowChart created = flowCharts.create(project.id(), "Main");

		FlowChart renamed = flowCharts.save(created.withName("Renamed"));

		assertEquals("Renamed", renamed.name());
		assertEquals(created.createdAt(), renamed.createdAt());
		Project reloaded = projects.findById(project.id()).orElseThrow();
		assertFalse(reloaded.updatedAt().isBefore(renamed.updatedAt()));
	}

	@Test
	void saveToDuplicateNameFails() {
		flowCharts.create(project.id(), "First");
		FlowChart second = flowCharts.create(project.id(), "Second");

		assertThrows(DuplicateNameException.class, () -> flowCharts.save(second.withName("first")));
	}

	@Test
	void failedSaveLeavesPreviousContent() {
		FlowChart saved = flowCharts.save(withSampleGraph(flowCharts.create(project.id(), "Main")));
		flowCharts.create(project.id(), "Taken");

		assertThrows(DuplicateNameException.class, () -> flowCharts.save(saved.withName("Taken")));

		assertEquals(saved, flowCharts.findById(saved.id()).orElseThrow());
	}

	@Test
	void flowChartCanMoveToAnotherProject() {
		Project other = projects.create("Other", null);
		FlowChart created = flowCharts.create(project.id(), "Main");

		flowCharts.save(created.withProject(other.id()));

		assertTrue(flowCharts.findByProject(project.id()).isEmpty());
		assertEquals(1, flowCharts.findByProject(other.id()).size());
	}

	@Test
	void saveOfMissingFlowChartFails() {
		FlowChart created = flowCharts.create(project.id(), "Main");
		flowCharts.delete(created.id());

		assertThrows(PersistenceException.class, () -> flowCharts.save(created));
	}

	@Test
	void findByProjectIsSortedByName() {
		flowCharts.create(project.id(), "beta");
		flowCharts.create(project.id(), "Alpha");

		assertEquals(List.of("Alpha", "beta"),
				flowCharts.findByProject(project.id()).stream().map(FlowChart::name).toList());
	}

	@Test
	void deleteRemovesWholeGraph() {
		FlowChart saved = flowCharts.save(withSampleGraph(flowCharts.create(project.id(), "Main")));

		assertTrue(flowCharts.delete(saved.id()));

		assertTrue(flowCharts.findById(saved.id()).isEmpty());
		for (String table : List.of("node", "node_constant", "link", "activation")) {
			assertEquals(0, countRows(table), table);
		}
		assertFalse(flowCharts.delete(saved.id()));
	}

	private int countRows(String table) {
		return db.query(c -> {
			try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM " + table)) {
				rs.next();
				return rs.getInt(1);
			}
		});
	}
}
