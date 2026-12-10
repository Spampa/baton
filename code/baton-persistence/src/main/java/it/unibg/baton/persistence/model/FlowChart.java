package it.unibg.baton.persistence.model;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Flow chart salvato (RF-03): blocchi posizionati, collegamenti e attivazioni.
 *
 * <p>Il costruttore verifica che il grafo sia coerente: identificativi dei nodi univoci,
 * collegamenti e attivazioni che puntano a nodi esistenti, al massimo un collegamento per
 * ogni campo di ingresso. La compatibilità tra i campi collegati viene invece verificata dal
 * core quando il flow chart viene trasformato in {@code Workflow}.</p>
 *
 * @param id          identificativo assegnato dal database
 * @param projectId   progetto a cui appartiene
 * @param name        nome, univoco nel progetto (maiuscole e minuscole non contano)
 * @param nodes       blocchi del flow chart
 * @param links       collegamenti tra campi di uscita e di ingresso
 * @param activations attivazioni condizionate dei nodi
 * @param createdAt   istante di creazione
 * @param updatedAt   istante dell'ultimo salvataggio
 */
public record FlowChart(long id, long projectId, String name, List<NodeData> nodes, List<Link> links,
		List<Activation> activations, Instant createdAt, Instant updatedAt) {

	public FlowChart {
		name = Checks.name(name, "Flow chart name");
		nodes = nodes == null ? List.of() : List.copyOf(nodes);
		links = links == null ? List.of() : List.copyOf(links);
		activations = activations == null ? List.of() : List.copyOf(activations);
		validateGraph(nodes, links, activations);
	}

	public FlowChart withName(String name) {
		return new FlowChart(id, projectId, name, nodes, links, activations, createdAt, updatedAt);
	}

	public FlowChart withProject(long projectId) {
		return new FlowChart(id, projectId, name, nodes, links, activations, createdAt, updatedAt);
	}

	public FlowChart withGraph(List<NodeData> nodes, List<Link> links, List<Activation> activations) {
		return new FlowChart(id, projectId, name, nodes, links, activations, createdAt, updatedAt);
	}

	public Optional<NodeData> node(int nodeId) {
		return nodes.stream().filter(n -> n.id() == nodeId).findFirst();
	}

	/** Primo identificativo libero per un nuovo nodo. */
	public int nextNodeId() {
		return nodes.stream().mapToInt(NodeData::id).max().orElse(-1) + 1;
	}

	private static void validateGraph(List<NodeData> nodes, List<Link> links, List<Activation> activations) {
		Set<Integer> ids = new HashSet<>();
		for (NodeData node : nodes) {
			if (!ids.add(node.id())) {
				throw new IllegalArgumentException("Duplicated node id " + node.id());
			}
		}

		Set<String> targets = new HashSet<>();
		for (Link link : links) {
			requireNode(ids, link.sourceNode(), link);
			requireNode(ids, link.targetNode(), link);
			if (!targets.add(link.targetNode() + "/" + link.targetKey())) {
				throw new IllegalArgumentException("Input '%s' of node %d has more than one link"
						.formatted(link.targetKey(), link.targetNode()));
			}
		}

		Set<String> activated = new HashSet<>();
		for (Activation activation : activations) {
			requireNode(ids, activation.activatorNode(), activation);
			requireNode(ids, activation.targetNode(), activation);
			if (!activated.add(activation.activatorNode() + "/" + activation.targetNode())) {
				throw new IllegalArgumentException("Node %d is activated more than once by node %d"
						.formatted(activation.targetNode(), activation.activatorNode()));
			}
		}
	}

	private static void requireNode(Set<Integer> ids, int nodeId, Object owner) {
		if (!ids.contains(nodeId)) {
			throw new IllegalArgumentException("%s refers to missing node %d".formatted(owner, nodeId));
		}
	}
}
