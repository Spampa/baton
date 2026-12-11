package it.unibg.baton.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

class DatabaseManagerTest extends DatabaseTest {

	@Test
	void createsDatabaseFileAndSchemaOnFirstAccess() {
		assertTrue(Files.exists(tempDir.resolve("baton-test.db")));
		assertEquals(Set.of("project", "flow_chart", "node", "node_constant", "link", "activation"), tableNames());
		assertEquals(DatabaseManager.SCHEMA_VERSION, pragma("user_version"));
	}

	@Test
	void createsMissingParentDirectories() {
		DatabaseManager.shutdown();
		Path nested = tempDir.resolve("a").resolve("b").resolve("baton.db");
		DatabaseManager.setDatabasePath(nested);

		DatabaseManager.getInstance();

		assertTrue(Files.exists(nested));
	}

	@Test
	void foreignKeysAreEnforced() {
		assertEquals(1, pragma("foreign_keys"));
	}

	@Test
	void getInstanceReturnsSameInstance() {
		assertSame(db, DatabaseManager.getInstance());
	}

	@Test
	void pathCannotChangeWhileOpen() {
		assertThrows(IllegalStateException.class, () -> DatabaseManager.setDatabasePath(tempDir.resolve("other.db")));
	}

	@Test
	void dataSurvivesReopening() {
		new ProjectRepository(db).create("Persistent", null);
		DatabaseManager.shutdown();

		DatabaseManager reopened = DatabaseManager.getInstance();

		assertTrue(new ProjectRepository(reopened).findByName("Persistent").isPresent());
	}

	@Test
	void closedManagerRejectsOperations() {
		DatabaseManager old = db;
		DatabaseManager.shutdown();

		assertThrows(PersistenceException.class, () -> new ProjectRepository(old).findAll());
	}

	@Test
	void newerSchemaVersionIsRejected() {
		db.query(c -> {
			try (Statement st = c.createStatement()) {
				st.execute("PRAGMA user_version = " + (DatabaseManager.SCHEMA_VERSION + 1));
			}
			return null;
		});
		DatabaseManager.shutdown();

		assertThrows(PersistenceException.class, DatabaseManager::getInstance);
	}

	@Test
	void transactionIsRolledBackOnError() {
		ProjectRepository projects = new ProjectRepository(db);

		assertThrows(IllegalStateException.class, () -> db.inTransaction(c -> {
			projects.create("Rolled back", null);
			throw new IllegalStateException("boom");
		}));

		assertTrue(projects.findAll().isEmpty());
	}

	@Test
	void sqlErrorsBecomePersistenceExceptions() {
		assertThrows(PersistenceException.class, () -> db.query(c -> {
			try (Statement st = c.createStatement()) {
				st.execute("SELECT * FROM no_such_table");
			}
			return null;
		}));
	}

	@Test
	void schemaResourceIsSplitIntoStatements() {
		List<String> statements = DatabaseManager.loadSchema();

		assertFalse(statements.isEmpty());
		statements.forEach(sql -> assertTrue(sql.startsWith("CREATE"), sql));
	}

	@Test
	void defaultPathIsInUserHome() {
		Path expected = Path.of(System.getProperty("user.home"), ".baton", "baton.db");

		assertEquals(expected, DatabaseManager.defaultPath());
	}

	private Set<String> tableNames() {
		return db.query(c -> {
			Set<String> names = new HashSet<>();
			try (Statement st = c.createStatement();
					ResultSet rs = st.executeQuery(
							"SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%'")) {
				while (rs.next()) {
					names.add(rs.getString(1));
				}
			}
			return names;
		});
	}

	private int pragma(String name) {
		return db.query(c -> {
			try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("PRAGMA " + name)) {
				return rs.next() ? rs.getInt(1) : -1;
			}
		});
	}
}
