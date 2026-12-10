package it.unibg.baton.persistence;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Unico punto di accesso al database SQLite di Baton (Singleton, Design sezione 3.2.3).
 *
 * <p>Al primo {@link #getInstance()} apre la connessione e, se il database è vuoto, crea le
 * tabelle. Il file predefinito è {@code ~/.baton/baton.db}; il percorso viene calcolato a runtime
 * da {@code user.home}. I test possono impostare un database temporaneo con
 * {@link #setDatabasePath(Path)} prima del primo utilizzo e chiuderlo con {@link #shutdown()}.</p>
 *
 * <p>L'accesso alla connessione è serializzato: le operazioni vanno eseguite tramite
 * {@link #inTransaction(SqlWork)} o {@link #query(SqlWork)}, quindi la classe può essere usata
 * sia dal thread della UI sia da quello del {@code baton-engine}.</p>
 */
public final class DatabaseManager {

	/** Versione dello schema creato da {@code db/schema.sql}, salvata in {@code PRAGMA user_version}. */
	public static final int SCHEMA_VERSION = 1;

	private static final String SCHEMA_RESOURCE = "/db/schema.sql";

	private static DatabaseManager instance;
	private static Path databasePath;

	private final Path path;
	private final Object lock = new Object();
	private Connection connection;

	/** Operazione JDBC eseguita sulla connessione condivisa. */
	@FunctionalInterface
	public interface SqlWork<T> {
		T apply(Connection connection) throws SQLException;
	}

	private DatabaseManager(Path path) {
		this.path = path;
	}

	/**
	 * Imposta il file del database. Va chiamato prima del primo {@link #getInstance()}
	 * oppure dopo {@link #shutdown()}.
	 *
	 * @throws IllegalStateException se il database è già aperto
	 */
	public static synchronized void setDatabasePath(Path path) {
		Objects.requireNonNull(path, "path must not be null");
		if (instance != null) {
			throw new IllegalStateException("Database already open: call shutdown() before changing its path");
		}
		databasePath = path;
	}

	/**
	 * Restituisce l'istanza unica, aprendo il database al primo accesso.
	 *
	 * @throws PersistenceException se il database non può essere aperto o creato
	 */
	public static synchronized DatabaseManager getInstance() {
		if (instance == null) {
			DatabaseManager manager = new DatabaseManager(databasePath != null ? databasePath : defaultPath());
			manager.open();
			instance = manager;
		}
		return instance;
	}

	/** Chiude la connessione. Il successivo {@link #getInstance()} riapre il database. */
	public static synchronized void shutdown() {
		if (instance != null) {
			instance.close();
			instance = null;
		}
	}

	/** Percorso predefinito: {@code <user.home>/.baton/baton.db}. */
	public static Path defaultPath() {
		return Path.of(System.getProperty("user.home"), ".baton", "baton.db");
	}

	public Path getPath() {
		return path;
	}

	/**
	 * Esegue {@code work} in una transazione: commit se termina, rollback se lancia un'eccezione.
	 * Se è già attiva una transazione (chiamata annidata) il lavoro ne entra a far parte.
	 *
	 * @throws PersistenceException se il database segnala un errore
	 */
	public <T> T inTransaction(SqlWork<T> work) {
		synchronized (lock) {
			Connection c = connection();
			try {
				if (!c.getAutoCommit()) {
					return work.apply(c);
				}

				c.setAutoCommit(false);
				try {
					T result = work.apply(c);
					c.commit();
					return result;
				} catch (SQLException | RuntimeException e) {
					c.rollback();
					throw e;
				} finally {
					c.setAutoCommit(true);
				}
			} catch (SQLException e) {
				throw new PersistenceException("Database error: " + e.getMessage(), e);
			}
		}
	}

	/**
	 * Esegue {@code work} senza aprire una transazione esplicita (letture).
	 *
	 * @throws PersistenceException se il database segnala un errore
	 */
	public <T> T query(SqlWork<T> work) {
		synchronized (lock) {
			try {
				return work.apply(connection());
			} catch (SQLException e) {
				throw new PersistenceException("Database error: " + e.getMessage(), e);
			}
		}
	}

	private Connection connection() {
		if (connection == null) {
			throw new PersistenceException("Database is closed");
		}
		return connection;
	}

	private void open() {
		try {
			Path parent = path.toAbsolutePath().getParent();
			if (parent != null) {
				Files.createDirectories(parent);
			}

			connection = DriverManager.getConnection("jdbc:sqlite:" + path.toAbsolutePath());
			try (Statement st = connection.createStatement()) {
				st.execute("PRAGMA foreign_keys = ON");
			}
			migrate();
		} catch (IOException | SQLException | RuntimeException e) {
			close();
			throw new PersistenceException("Cannot open database " + path + ": " + e.getMessage(), e);
		}
	}

	private void migrate() throws SQLException {
		int version = userVersion();
		if (version == SCHEMA_VERSION) {
			return;
		}
		if (version > SCHEMA_VERSION) {
			throw new PersistenceException(
					"Database schema version %d is newer than supported version %d".formatted(version, SCHEMA_VERSION));
		}

		// version == 0: database nuovo. Le future versioni aggiungeranno qui i passi di migrazione.
		inTransaction(c -> {
			try (Statement st = c.createStatement()) {
				for (String sql : loadSchema()) {
					st.execute(sql);
				}
				st.execute("PRAGMA user_version = " + SCHEMA_VERSION);
			}
			return null;
		});
	}

	private int userVersion() throws SQLException {
		try (Statement st = connection.createStatement(); ResultSet rs = st.executeQuery("PRAGMA user_version")) {
			return rs.next() ? rs.getInt(1) : 0;
		}
	}

	static List<String> loadSchema() {
		try (InputStream in = DatabaseManager.class.getResourceAsStream(SCHEMA_RESOURCE)) {
			if (in == null) {
				throw new PersistenceException("Missing resource " + SCHEMA_RESOURCE);
			}
			String sql = new String(in.readAllBytes(), StandardCharsets.UTF_8);
			String withoutComments = sql.lines()
					.filter(line -> !line.strip().startsWith("--"))
					.collect(Collectors.joining("\n"));
			return Arrays.stream(withoutComments.split(";\\s*(\\n|$)"))
					.map(String::strip)
					.filter(s -> !s.isEmpty())
					.toList();
		} catch (IOException e) {
			throw new PersistenceException("Cannot read " + SCHEMA_RESOURCE, e);
		}
	}

	private void close() {
		synchronized (lock) {
			if (connection != null) {
				try {
					connection.close();
				} catch (SQLException ignored) {
					// la connessione viene comunque abbandonata
				}
				connection = null;
			}
		}
	}
}
