package it.unibg.baton.persistence;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import it.unibg.baton.persistence.model.Project;

/**
 * Operazioni CRUD sui progetti (RF-05). Eliminando un progetto vengono eliminati anche
 * tutti i suoi flow chart.
 */
public class ProjectRepository {
	private static final String COLUMNS = "id, name, description, created_at, updated_at";

	private final DatabaseManager db;

	public ProjectRepository() {
		this(DatabaseManager.getInstance());
	}

	public ProjectRepository(DatabaseManager db) {
		this.db = Objects.requireNonNull(db, "db must not be null");
	}

	/**
	 * Crea un nuovo progetto vuoto.
	 *
	 * @throws DuplicateNameException se esiste già un progetto con lo stesso nome
	 */
	public Project create(String name, String description) {
		Instant createdAt = now();
		Project draft = new Project(0, name, description, createdAt, createdAt);

		return db.inTransaction(c -> {
			requireFreeName(c, draft.name(), null);
			try (PreparedStatement ps = c.prepareStatement(
					"INSERT INTO project (name, description, created_at, updated_at) VALUES (?, ?, ?, ?)")) {
				ps.setString(1, draft.name());
				ps.setString(2, draft.description());
				ps.setString(3, draft.createdAt().toString());
				ps.setString(4, draft.updatedAt().toString());
				ps.executeUpdate();
			}
			return new Project(lastInsertId(c), draft.name(), draft.description(), draft.createdAt(),
					draft.updatedAt());
		});
	}

	public Optional<Project> findById(long id) {
		return db.query(c -> {
			try (PreparedStatement ps = c.prepareStatement("SELECT " + COLUMNS + " FROM project WHERE id = ?")) {
				ps.setLong(1, id);
				try (ResultSet rs = ps.executeQuery()) {
					return rs.next() ? Optional.of(map(rs)) : Optional.empty();
				}
			}
		});
	}

	public Optional<Project> findByName(String name) {
		return db.query(c -> {
			try (PreparedStatement ps = c.prepareStatement("SELECT " + COLUMNS + " FROM project WHERE name = ?")) {
				ps.setString(1, name == null ? null : name.strip());
				try (ResultSet rs = ps.executeQuery()) {
					return rs.next() ? Optional.of(map(rs)) : Optional.empty();
				}
			}
		});
	}

	/** Tutti i progetti, in ordine alfabetico. */
	public List<Project> findAll() {
		return db.query(c -> {
			List<Project> result = new ArrayList<>();
			try (PreparedStatement ps = c.prepareStatement(
					"SELECT " + COLUMNS + " FROM project ORDER BY name COLLATE NOCASE, id");
					ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					result.add(map(rs));
				}
			}
			return result;
		});
	}

	/**
	 * Salva nome e descrizione del progetto e aggiorna {@code updatedAt}.
	 *
	 * @return il progetto aggiornato
	 * @throws PersistenceException    se il progetto non esiste
	 * @throws DuplicateNameException se il nuovo nome è già usato da un altro progetto
	 */
	public Project update(Project project) {
		Objects.requireNonNull(project, "project must not be null");
		Instant updatedAt = now();

		return db.inTransaction(c -> {
			requireFreeName(c, project.name(), project.id());
			try (PreparedStatement ps = c.prepareStatement(
					"UPDATE project SET name = ?, description = ?, updated_at = ? WHERE id = ?")) {
				ps.setString(1, project.name());
				ps.setString(2, project.description());
				ps.setString(3, updatedAt.toString());
				ps.setLong(4, project.id());
				if (ps.executeUpdate() == 0) {
					throw new PersistenceException("Project %d does not exist".formatted(project.id()));
				}
			}
			return findById(project.id()).orElseThrow();
		});
	}

	/**
	 * Elimina il progetto e tutti i suoi flow chart.
	 *
	 * @return {@code false} se il progetto non esisteva
	 */
	public boolean delete(long id) {
		return db.inTransaction(c -> {
			try (PreparedStatement ps = c.prepareStatement("DELETE FROM project WHERE id = ?")) {
				ps.setLong(1, id);
				return ps.executeUpdate() > 0;
			}
		});
	}

	/** Aggiorna solo {@code updatedAt}: usato quando cambia un flow chart del progetto. */
	static void touch(Connection c, long id, Instant when) throws SQLException {
		try (PreparedStatement ps = c.prepareStatement("UPDATE project SET updated_at = ? WHERE id = ?")) {
			ps.setString(1, when.toString());
			ps.setLong(2, id);
			ps.executeUpdate();
		}
	}

	static boolean exists(Connection c, long id) throws SQLException {
		try (PreparedStatement ps = c.prepareStatement("SELECT 1 FROM project WHERE id = ?")) {
			ps.setLong(1, id);
			try (ResultSet rs = ps.executeQuery()) {
				return rs.next();
			}
		}
	}

	private static void requireFreeName(Connection c, String name, Long excludedId) throws SQLException {
		try (PreparedStatement ps = c.prepareStatement("SELECT 1 FROM project WHERE name = ? AND id IS NOT ?")) {
			ps.setString(1, name);
			if (excludedId == null) {
				ps.setNull(2, java.sql.Types.INTEGER);
			} else {
				ps.setLong(2, excludedId);
			}
			try (ResultSet rs = ps.executeQuery()) {
				if (rs.next()) {
					throw new DuplicateNameException("A project named '%s' already exists".formatted(name));
				}
			}
		}
	}

	static long lastInsertId(Connection c) throws SQLException {
		try (PreparedStatement ps = c.prepareStatement("SELECT last_insert_rowid()");
				ResultSet rs = ps.executeQuery()) {
			rs.next();
			return rs.getLong(1);
		}
	}

	static Instant now() {
		return Instant.now().truncatedTo(ChronoUnit.MILLIS);
	}

	private static Project map(ResultSet rs) throws SQLException {
		return new Project(
				rs.getLong("id"),
				rs.getString("name"),
				rs.getString("description"),
				Instant.parse(rs.getString("created_at")),
				Instant.parse(rs.getString("updated_at")));
	}
}
