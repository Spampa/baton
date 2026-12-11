package it.unibg.baton.persistence;

import java.nio.file.Path;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

/** Base dei test che usano un database temporaneo, senza toccare quello dell'utente. */
abstract class DatabaseTest {

	@TempDir
	Path tempDir;

	DatabaseManager db;

	@BeforeEach
	void openDatabase() {
		DatabaseManager.shutdown();
		DatabaseManager.setDatabasePath(tempDir.resolve("baton-test.db"));
		db = DatabaseManager.getInstance();
	}

	@AfterEach
	void closeDatabase() {
		DatabaseManager.shutdown();
	}
}
