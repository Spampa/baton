package it.unibg.baton.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import it.unibg.baton.persistence.model.Project;

class ProjectRepositoryTest extends DatabaseTest {

	private ProjectRepository projects;

	@BeforeEach
	void setUp() {
		projects = new ProjectRepository(db);
	}

	@Test
	void createdProjectCanBeFound() {
		Project created = projects.create("Demo", "My first project");

		assertTrue(created.id() > 0);
		assertEquals(created, projects.findById(created.id()).orElseThrow());
		assertEquals(created, projects.findByName("demo").orElseThrow());
	}

	@Test
	void nameIsTrimmedAndBlankDescriptionBecomesNull() {
		Project created = projects.create("  Demo  ", "  ");

		assertEquals("Demo", created.name());
		assertNull(created.description());
	}

	@Test
	void blankNameIsRejected() {
		assertThrows(IllegalArgumentException.class, () -> projects.create(" ", null));
	}

	@Test
	void duplicateNameIsRejectedIgnoringCase() {
		projects.create("Demo", null);

		assertThrows(DuplicateNameException.class, () -> projects.create("DEMO", null));
	}

	@Test
	void findAllIsSortedByName() {
		projects.create("beta", null);
		projects.create("Alpha", null);
		projects.create("gamma", null);

		assertEquals(List.of("Alpha", "beta", "gamma"), projects.findAll().stream().map(Project::name).toList());
	}

	@Test
	void missingProjectIsEmpty() {
		assertTrue(projects.findById(42).isEmpty());
	}

	@Test
	void updateChangesNameAndDescription() {
		Project created = projects.create("Demo", "old");

		Project updated = projects.update(created.withName("Renamed").withDescription("new"));

		assertEquals("Renamed", updated.name());
		assertEquals("new", updated.description());
		assertEquals(created.createdAt(), updated.createdAt());
		assertFalse(updated.updatedAt().isBefore(created.updatedAt()));
		assertEquals(updated, projects.findById(created.id()).orElseThrow());
	}

	@Test
	void updateKeepsOwnNameWithDifferentCase() {
		Project created = projects.create("Demo", null);

		assertEquals("DEMO", projects.update(created.withName("DEMO")).name());
	}

	@Test
	void updateToNameOfAnotherProjectIsRejected() {
		projects.create("First", null);
		Project second = projects.create("Second", null);

		assertThrows(DuplicateNameException.class, () -> projects.update(second.withName("first")));
	}

	@Test
	void updateOfMissingProjectFails() {
		Project ghost = projects.create("Ghost", null);
		projects.delete(ghost.id());

		assertThrows(PersistenceException.class, () -> projects.update(ghost.withName("Still ghost")));
	}

	@Test
	void deleteRemovesProjectAndItsFlowCharts() {
		FlowChartRepository flowCharts = new FlowChartRepository(db);
		Project project = projects.create("Demo", null);
		long chartId = flowCharts.create(project.id(), "Main").id();

		assertTrue(projects.delete(project.id()));

		assertTrue(projects.findById(project.id()).isEmpty());
		assertTrue(flowCharts.findById(chartId).isEmpty());
		assertFalse(projects.delete(project.id()));
	}
}
