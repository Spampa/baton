package it.unibg.baton.persistence;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import it.unibg.baton.persistence.model.Activation;
import it.unibg.baton.persistence.model.FlowChart;
import it.unibg.baton.persistence.model.Link;
import it.unibg.baton.persistence.model.NodeData;
import it.unibg.baton.persistence.model.Project;

/**
 * Esportazione e caricamento dei progetti in un file JSON (RF-09), per spostarli tra
 * dispositivi diversi senza perdere dati.
 *
 * <p>Il file contiene il progetto con tutti i suoi flow chart. Gli identificativi assegnati dal
 * database non vengono esportati: al caricamento il progetto riceve nuovi identificativi e, se il
 * nome è già usato, un suffisso numerico (es. {@code "Demo (2)"}).</p>
 */
public class ProjectExchange {
	static final String FORMAT = "baton-project";
	static final int FORMAT_VERSION = 1;

	private final DatabaseManager db;
	private final ProjectRepository projects;
	private final FlowChartRepository flowCharts;
	private final Gson gson = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

	public ProjectExchange() {
		this(DatabaseManager.getInstance());
	}

	public ProjectExchange(DatabaseManager db) {
		this.db = Objects.requireNonNull(db, "db must not be null");
		this.projects = new ProjectRepository(db);
		this.flowCharts = new FlowChartRepository(db);
	}

	/**
	 * Scrive il progetto e tutti i suoi flow chart nel file indicato, sovrascrivendolo.
	 *
	 * @throws PersistenceException se il progetto non esiste o il file non può essere scritto
	 */
	public void exportProject(long projectId, Path target) {
		Objects.requireNonNull(target, "target must not be null");

		ProjectFile file = db.query(c -> {
			Project project = projects.findById(projectId).orElseThrow(
					() -> new PersistenceException("Project %d does not exist".formatted(projectId)));
			List<FlowChartDto> charts = flowCharts.findByProject(projectId).stream()
					.map(ProjectExchange::toDto)
					.toList();
			return new ProjectFile(FORMAT, FORMAT_VERSION, Instant.now().toString(),
					new ProjectDto(project.name(), project.description()), charts);
		});

		try {
			Path parent = target.toAbsolutePath().getParent();
			if (parent != null) {
				Files.createDirectories(parent);
			}
			try (Writer out = Files.newBufferedWriter(target, StandardCharsets.UTF_8)) {
				gson.toJson(file, out);
			}
		} catch (IOException e) {
			throw new PersistenceException("Cannot write " + target + ": " + e.getMessage(), e);
		}
	}

	/**
	 * Crea un nuovo progetto a partire da un file esportato. L'operazione è atomica: se il file
	 * non è valido il database non viene modificato.
	 *
	 * @return il progetto creato
	 * @throws PersistenceException se il file non può essere letto o non è un progetto Baton valido
	 */
	public Project importProject(Path source) {
		Objects.requireNonNull(source, "source must not be null");

		ProjectFile file;
		try (Reader in = Files.newBufferedReader(source, StandardCharsets.UTF_8)) {
			file = gson.fromJson(in, ProjectFile.class);
		} catch (IOException e) {
			throw new PersistenceException("Cannot read " + source + ": " + e.getMessage(), e);
		} catch (JsonParseException e) {
			throw new PersistenceException("Invalid project file " + source + ": " + e.getMessage(), e);
		}
		validate(file, source);

		try {
			return db.inTransaction(c -> {
				Project project = projects.create(freeName(file.project().name()), file.project().description());
				for (FlowChartDto dto : file.flowCharts()) {
					FlowChart created = flowCharts.create(project.id(), dto.name());
					flowCharts.save(fromDto(created, dto));
				}
				return projects.findById(project.id()).orElseThrow();
			});
		} catch (IllegalArgumentException e) {
			throw new PersistenceException("Invalid project file " + source + ": " + e.getMessage(), e);
		}
	}

	private static void validate(ProjectFile file, Path source) {
		if (file == null || !FORMAT.equals(file.format())) {
			throw new PersistenceException(source + " is not a Baton project file");
		}
		if (file.version() != FORMAT_VERSION) {
			throw new PersistenceException("Unsupported project file version %d (supported: %d)"
					.formatted(file.version(), FORMAT_VERSION));
		}
		if (file.project() == null || file.flowCharts() == null) {
			throw new PersistenceException("Invalid project file " + source + ": missing project data");
		}
	}

	private String freeName(String name) {
		String base = name == null ? "" : name.strip();
		String candidate = base;
		for (int i = 2; projects.findByName(candidate).isPresent(); i++) {
			candidate = "%s (%d)".formatted(base, i);
		}
		return candidate;
	}

	private static FlowChartDto toDto(FlowChart fc) {
		List<NodeDto> nodes = fc.nodes().stream().map(n -> {
			Map<String, ConstantDto> constants = new LinkedHashMap<>();
			n.constants().forEach((key, value) -> constants.put(key,
					new ConstantDto(ConstantCodec.typeOf(value), ConstantCodec.encode(value))));
			return new NodeDto(n.id(), n.blockType(), n.label(), n.description(), n.x(), n.y(), constants);
		}).toList();

		List<LinkDto> links = fc.links().stream()
				.map(l -> new LinkDto(l.sourceNode(), l.sourceKey(), l.targetNode(), l.targetKey()))
				.toList();
		List<ActivationDto> activations = fc.activations().stream()
				.map(a -> new ActivationDto(a.activatorNode(), a.exitName(), a.targetNode()))
				.toList();

		return new FlowChartDto(fc.name(), nodes, links, activations);
	}

	private static FlowChart fromDto(FlowChart target, FlowChartDto dto) {
		List<NodeData> nodes = orEmpty(dto.nodes()).stream().map(n -> {
			Map<String, Object> constants = new LinkedHashMap<>();
			if (n.constants() != null) {
				n.constants().forEach((key, value) -> {
					if (value == null) {
						throw new IllegalArgumentException("Constant '%s' has no value".formatted(key));
					}
					constants.put(key, ConstantCodec.decode(value.type(), value.value()));
				});
			}
			return new NodeData(n.id(), n.blockType(), n.label(), n.description(), n.x(), n.y(), constants);
		}).toList();

		List<Link> links = orEmpty(dto.links()).stream()
				.map(l -> new Link(l.sourceNode(), l.sourceKey(), l.targetNode(), l.targetKey()))
				.toList();
		List<Activation> activations = orEmpty(dto.activations()).stream()
				.map(a -> new Activation(a.activatorNode(), a.exitName(), a.targetNode()))
				.toList();

		return target.withGraph(nodes, links, activations);
	}

	private static <T> List<T> orEmpty(List<T> list) {
		return list == null ? List.of() : list;
	}

	// Struttura del file JSON: indipendente dal modello, così il formato resta stabile.

	record ProjectFile(String format, int version, String exportedAt, ProjectDto project,
			List<FlowChartDto> flowCharts) {
	}

	record ProjectDto(String name, String description) {
	}

	record FlowChartDto(String name, List<NodeDto> nodes, List<LinkDto> links, List<ActivationDto> activations) {
	}

	record NodeDto(int id, String blockType, String label, String description, double x, double y,
			Map<String, ConstantDto> constants) {
	}

	record ConstantDto(String type, String value) {
	}

	record LinkDto(int sourceNode, String sourceKey, int targetNode, String targetKey) {
	}

	record ActivationDto(int activatorNode, String exitName, int targetNode) {
	}
}
