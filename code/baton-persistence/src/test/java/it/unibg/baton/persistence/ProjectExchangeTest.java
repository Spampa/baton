package it.unibg.baton.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import it.unibg.baton.persistence.model.FlowChart;
import it.unibg.baton.persistence.model.Project;

class ProjectExchangeTest extends DatabaseTest {

	private ProjectRepository projects;
	private FlowChartRepository flowCharts;
	private ProjectExchange exchange;

	@BeforeEach
	void setUp() {
		projects = new ProjectRepository(db);
		flowCharts = new FlowChartRepository(db);
		exchange = new ProjectExchange(db);
	}

	private Project sampleProject() {
		Project project = projects.create("Demo", "Exported project");
		flowCharts.save(FlowChartRepositoryTest.withSampleGraph(flowCharts.create(project.id(), "Main")));
		flowCharts.create(project.id(), "Empty");
		return project;
	}

	@Test
	void exportedProjectIsImportedWithSameContent() {
		Project original = sampleProject();
		Path file = tempDir.resolve("export").resolve("demo.json");

		exchange.exportProject(original.id(), file);
		Project imported = exchange.importProject(file);

		assertEquals("Demo (2)", imported.name()); // "Demo" esiste già
		assertEquals(original.description(), imported.description());
		assertSameCharts(flowCharts.findByProject(original.id()), flowCharts.findByProject(imported.id()));
	}

	@Test
	void importIntoAnotherDatabaseKeepsName() {
		Project original = sampleProject();
		List<FlowChart> originalCharts = flowCharts.findByProject(original.id());
		Path file = tempDir.resolve("demo.json");
		exchange.exportProject(original.id(), file);

		DatabaseManager.shutdown();
		DatabaseManager.setDatabasePath(tempDir.resolve("other-device.db"));
		DatabaseManager other = DatabaseManager.getInstance();
		Project imported = new ProjectExchange(other).importProject(file);

		assertEquals("Demo", imported.name());
		assertSameCharts(originalCharts, new FlowChartRepository(other).findByProject(imported.id()));
	}

	@Test
	void repeatedImportsGetIncreasingSuffix() {
		Path file = tempDir.resolve("demo.json");
		exchange.exportProject(sampleProject().id(), file);

		exchange.importProject(file);

		assertEquals("Demo (3)", exchange.importProject(file).name());
	}

	@Test
	void exportOfMissingProjectFails() {
		assertThrows(PersistenceException.class, () -> exchange.exportProject(42, tempDir.resolve("x.json")));
	}

	@Test
	void missingFileFails() {
		assertThrows(PersistenceException.class, () -> exchange.importProject(tempDir.resolve("missing.json")));
	}

	@Test
	void malformedJsonFails() throws IOException {
		Path file = write("{ not json");

		assertThrows(PersistenceException.class, () -> exchange.importProject(file));
	}

	@Test
	void fileOfAnotherFormatFails() throws IOException {
		Path file = write("{\"format\": \"something-else\", \"version\": 1}");

		assertThrows(PersistenceException.class, () -> exchange.importProject(file));
	}

	@Test
	void unsupportedVersionFails() throws IOException {
		Path file = write("{\"format\": \"baton-project\", \"version\": 99, \"project\": {\"name\": \"X\"}, "
				+ "\"flowCharts\": []}");

		assertThrows(PersistenceException.class, () -> exchange.importProject(file));
	}

	@Test
	void invalidGraphIsRejectedWithoutPartialImport() throws IOException {
		Path file = write("""
				{
				  "format": "baton-project",
				  "version": 1,
				  "project": { "name": "Broken" },
				  "flowCharts": [
				    { "name": "Ok", "nodes": [], "links": [], "activations": [] },
				    { "name": "Bad",
				      "nodes": [ { "id": 0, "blockType": "TriggerBlock", "x": 0, "y": 0 } ],
				      "links": [ { "sourceNode": 0, "sourceKey": "out", "targetNode": 9, "targetKey": "in" } ],
				      "activations": [] }
				  ]
				}
				""");

		assertThrows(PersistenceException.class, () -> exchange.importProject(file));

		assertTrue(projects.findAll().isEmpty());
	}

	private Path write(String json) throws IOException {
		Path file = tempDir.resolve("input.json");
		Files.writeString(file, json, StandardCharsets.UTF_8);
		return file;
	}

	private static void assertSameCharts(List<FlowChart> expected, List<FlowChart> actual) {
		assertEquals(expected.size(), actual.size());
		for (int i = 0; i < expected.size(); i++) {
			FlowChart e = expected.get(i);
			FlowChart a = actual.get(i);
			assertEquals(e.name(), a.name());
			assertEquals(e.nodes(), a.nodes());
			assertEquals(e.links(), a.links());
			assertEquals(e.activations(), a.activations());
		}
	}
}
