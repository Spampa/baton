package it.unibg.baton.persistence;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import it.unibg.baton.persistence.model.Activation;
import it.unibg.baton.persistence.model.FlowChart;
import it.unibg.baton.persistence.model.Link;
import it.unibg.baton.persistence.model.NodeData;

/**
 * Operazioni CRUD sui flow chart (RF-03). Un flow chart viene sempre letto e salvato per
 * intero: blocchi, parametri costanti, collegamenti e attivazioni.
 */
public class FlowChartRepository {
	private static final String COLUMNS = "id, project_id, name, created_at, updated_at";

	private final DatabaseManager db;

	public FlowChartRepository() {
		this(DatabaseManager.getInstance());
	}

	public FlowChartRepository(DatabaseManager db) {
		this.db = Objects.requireNonNull(db, "db must not be null");
	}

	/**
	 * Crea un flow chart vuoto nel progetto indicato.
	 *
	 * @throws PersistenceException    se il progetto non esiste
	 * @throws DuplicateNameException se il progetto contiene già un flow chart con lo stesso nome
	 */
	public FlowChart create(long projectId, String name) {
		Instant createdAt = ProjectRepository.now();
		FlowChart draft = new FlowChart(0, projectId, name, List.of(), List.of(), List.of(), createdAt, createdAt);

		return db.inTransaction(c -> {
			requireProject(c, projectId);
			requireFreeName(c, projectId, draft.name(), null);
			try (PreparedStatement ps = c.prepareStatement(
					"INSERT INTO flow_chart (project_id, name, created_at, updated_at) VALUES (?, ?, ?, ?)")) {
				ps.setLong(1, projectId);
				ps.setString(2, draft.name());
				ps.setString(3, createdAt.toString());
				ps.setString(4, createdAt.toString());
				ps.executeUpdate();
			}
			long id = ProjectRepository.lastInsertId(c);
			ProjectRepository.touch(c, projectId, createdAt);
			return new FlowChart(id, projectId, draft.name(), List.of(), List.of(), List.of(), createdAt, createdAt);
		});
	}

	public Optional<FlowChart> findById(long id) {
		return db.query(c -> {
			try (PreparedStatement ps = c.prepareStatement("SELECT " + COLUMNS + " FROM flow_chart WHERE id = ?")) {
				ps.setLong(1, id);
				try (ResultSet rs = ps.executeQuery()) {
					return rs.next() ? Optional.of(load(c, rs)) : Optional.empty();
				}
			}
		});
	}

	/** Tutti i flow chart del progetto, in ordine alfabetico. */
	public List<FlowChart> findByProject(long projectId) {
		return db.query(c -> {
			List<FlowChart> result = new ArrayList<>();
			try (PreparedStatement ps = c.prepareStatement("SELECT " + COLUMNS
					+ " FROM flow_chart WHERE project_id = ? ORDER BY name COLLATE NOCASE, id")) {
				ps.setLong(1, projectId);
				try (ResultSet rs = ps.executeQuery()) {
					while (rs.next()) {
						result.add(load(c, rs));
					}
				}
			}
			return result;
		});
	}

	/**
	 * Salva il flow chart sostituendo il contenuto precedente, in una sola transazione.
	 * Aggiorna {@code updatedAt} del flow chart e del progetto.
	 *
	 * @return il flow chart così come è stato salvato
	 * @throws PersistenceException    se il flow chart o il progetto non esistono
	 * @throws DuplicateNameException se il progetto contiene già un altro flow chart con lo stesso nome
	 */
	public FlowChart save(FlowChart flowChart) {
		Objects.requireNonNull(flowChart, "flowChart must not be null");
		Instant updatedAt = ProjectRepository.now();

		return db.inTransaction(c -> {
			long previousProject = projectOf(c, flowChart.id());
			requireProject(c, flowChart.projectId());
			requireFreeName(c, flowChart.projectId(), flowChart.name(), flowChart.id());

			try (PreparedStatement ps = c.prepareStatement(
					"UPDATE flow_chart SET project_id = ?, name = ?, updated_at = ? WHERE id = ?")) {
				ps.setLong(1, flowChart.projectId());
				ps.setString(2, flowChart.name());
				ps.setString(3, updatedAt.toString());
				ps.setLong(4, flowChart.id());
				ps.executeUpdate();
			}

			try (PreparedStatement ps = c.prepareStatement("DELETE FROM node WHERE flow_chart_id = ?")) {
				ps.setLong(1, flowChart.id());
				ps.executeUpdate(); // le tabelle figlie vengono svuotate da ON DELETE CASCADE
			}
			insertGraph(c, flowChart);

			ProjectRepository.touch(c, flowChart.projectId(), updatedAt);
			if (previousProject != flowChart.projectId()) {
				ProjectRepository.touch(c, previousProject, updatedAt);
			}
			return findById(flowChart.id()).orElseThrow();
		});
	}

	/**
	 * Elimina il flow chart e tutto il suo contenuto.
	 *
	 * @return {@code false} se il flow chart non esisteva
	 */
	public boolean delete(long id) {
		return db.inTransaction(c -> {
			Optional<Long> project = findProjectOf(c, id);
			if (project.isEmpty()) {
				return false;
			}
			try (PreparedStatement ps = c.prepareStatement("DELETE FROM flow_chart WHERE id = ?")) {
				ps.setLong(1, id);
				ps.executeUpdate();
			}
			ProjectRepository.touch(c, project.get(), ProjectRepository.now());
			return true;
		});
	}

	private static void insertGraph(Connection c, FlowChart fc) throws SQLException {
		try (PreparedStatement nodes = c.prepareStatement("INSERT INTO node "
				+ "(flow_chart_id, node_id, block_type, label, description, pos_x, pos_y) VALUES (?, ?, ?, ?, ?, ?, ?)");
				PreparedStatement constants = c.prepareStatement("INSERT INTO node_constant "
						+ "(flow_chart_id, node_id, field_key, value_type, value) VALUES (?, ?, ?, ?, ?)")) {
			for (NodeData n : fc.nodes()) {
				nodes.setLong(1, fc.id());
				nodes.setInt(2, n.id());
				nodes.setString(3, n.blockType());
				setNullableString(nodes, 4, n.label());
				setNullableString(nodes, 5, n.description());
				nodes.setDouble(6, n.x());
				nodes.setDouble(7, n.y());
				nodes.addBatch();

				for (Map.Entry<String, Object> e : n.constants().entrySet()) {
					constants.setLong(1, fc.id());
					constants.setInt(2, n.id());
					constants.setString(3, e.getKey());
					constants.setString(4, ConstantCodec.typeOf(e.getValue()));
					constants.setString(5, ConstantCodec.encode(e.getValue()));
					constants.addBatch();
				}
			}
			nodes.executeBatch();
			constants.executeBatch();
		}

		try (PreparedStatement ps = c.prepareStatement("INSERT INTO link "
				+ "(flow_chart_id, source_node, source_key, target_node, target_key) VALUES (?, ?, ?, ?, ?)")) {
			for (Link l : fc.links()) {
				ps.setLong(1, fc.id());
				ps.setInt(2, l.sourceNode());
				ps.setString(3, l.sourceKey());
				ps.setInt(4, l.targetNode());
				ps.setString(5, l.targetKey());
				ps.addBatch();
			}
			ps.executeBatch();
		}

		try (PreparedStatement ps = c.prepareStatement("INSERT INTO activation "
				+ "(flow_chart_id, activator_node, exit_name, target_node) VALUES (?, ?, ?, ?)")) {
			for (Activation a : fc.activations()) {
				ps.setLong(1, fc.id());
				ps.setInt(2, a.activatorNode());
				ps.setString(3, a.exitName());
				ps.setInt(4, a.targetNode());
				ps.addBatch();
			}
			ps.executeBatch();
		}
	}

	private static FlowChart load(Connection c, ResultSet row) throws SQLException {
		long id = row.getLong("id");

		Map<Integer, Map<String, Object>> constants = new HashMap<>();
		try (PreparedStatement ps = c.prepareStatement("SELECT node_id, field_key, value_type, value "
				+ "FROM node_constant WHERE flow_chart_id = ? ORDER BY rowid")) {
			ps.setLong(1, id);
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					constants.computeIfAbsent(rs.getInt("node_id"), k -> new LinkedHashMap<>())
							.put(rs.getString("field_key"),
									ConstantCodec.decode(rs.getString("value_type"), rs.getString("value")));
				}
			}
		}

		List<NodeData> nodes = new ArrayList<>();
		try (PreparedStatement ps = c.prepareStatement("SELECT node_id, block_type, label, description, pos_x, pos_y "
				+ "FROM node WHERE flow_chart_id = ? ORDER BY rowid")) {
			ps.setLong(1, id);
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					int nodeId = rs.getInt("node_id");
					nodes.add(new NodeData(nodeId, rs.getString("block_type"), rs.getString("label"),
							rs.getString("description"), rs.getDouble("pos_x"), rs.getDouble("pos_y"),
							constants.getOrDefault(nodeId, Map.of())));
				}
			}
		}

		List<Link> links = new ArrayList<>();
		try (PreparedStatement ps = c.prepareStatement("SELECT source_node, source_key, target_node, target_key "
				+ "FROM link WHERE flow_chart_id = ? ORDER BY rowid")) {
			ps.setLong(1, id);
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					links.add(new Link(rs.getInt("source_node"), rs.getString("source_key"),
							rs.getInt("target_node"), rs.getString("target_key")));
				}
			}
		}

		List<Activation> activations = new ArrayList<>();
		try (PreparedStatement ps = c.prepareStatement("SELECT activator_node, exit_name, target_node "
				+ "FROM activation WHERE flow_chart_id = ? ORDER BY rowid")) {
			ps.setLong(1, id);
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					activations.add(new Activation(rs.getInt("activator_node"), rs.getString("exit_name"),
							rs.getInt("target_node")));
				}
			}
		}

		return new FlowChart(id, row.getLong("project_id"), row.getString("name"), nodes, links, activations,
				Instant.parse(row.getString("created_at")), Instant.parse(row.getString("updated_at")));
	}

	private static long projectOf(Connection c, long flowChartId) throws SQLException {
		return findProjectOf(c, flowChartId).orElseThrow(
				() -> new PersistenceException("Flow chart %d does not exist".formatted(flowChartId)));
	}

	private static Optional<Long> findProjectOf(Connection c, long flowChartId) throws SQLException {
		try (PreparedStatement ps = c.prepareStatement("SELECT project_id FROM flow_chart WHERE id = ?")) {
			ps.setLong(1, flowChartId);
			try (ResultSet rs = ps.executeQuery()) {
				return rs.next() ? Optional.of(rs.getLong(1)) : Optional.empty();
			}
		}
	}

	private static void requireProject(Connection c, long projectId) throws SQLException {
		if (!ProjectRepository.exists(c, projectId)) {
			throw new PersistenceException("Project %d does not exist".formatted(projectId));
		}
	}

	private static void requireFreeName(Connection c, long projectId, String name, Long excludedId)
			throws SQLException {
		try (PreparedStatement ps = c.prepareStatement(
				"SELECT 1 FROM flow_chart WHERE project_id = ? AND name = ? AND id IS NOT ?")) {
			ps.setLong(1, projectId);
			ps.setString(2, name);
			if (excludedId == null) {
				ps.setNull(3, Types.INTEGER);
			} else {
				ps.setLong(3, excludedId);
			}
			try (ResultSet rs = ps.executeQuery()) {
				if (rs.next()) {
					throw new DuplicateNameException(
							"Project %d already has a flow chart named '%s'".formatted(projectId, name));
				}
			}
		}
	}

	private static void setNullableString(PreparedStatement ps, int index, String value) throws SQLException {
		if (value == null) {
			ps.setNull(index, Types.VARCHAR);
		} else {
			ps.setString(index, value);
		}
	}
}
