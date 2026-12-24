package it.unibg.baton.persistence;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import it.unibg.baton.core.block.ValidationException;
import it.unibg.baton.core.engine.Workflow;

/**
 * Workflow ricostruito da un flow chart, con la corrispondenza tra gli identificativi dei nodi
 * salvati e quelli assegnati dal core.
 *
 * @param workflow  workflow eseguibile
 * @param engineIds identificativo salvato &rarr; identificativo nel {@link Workflow}
 */
public record AssembledWorkflow(Workflow workflow, Map<Integer, Integer> engineIds) {

	public AssembledWorkflow {
		engineIds = Map.copyOf(engineIds);
	}

	/**
	 * Esegue il workflow e restituisce le uscite di ogni nodo indicizzate con gli
	 * identificativi salvati, così la UI può associarle ai blocchi dell'editor.
	 */
	public Map<Integer, Map<String, Object>> execute() throws ValidationException {
		return toSavedIds(workflow.exec());
	}

	/**
	 * Come {@link #execute()}, ma solo per la parte di workflow che parte dal nodo indicato
	 * (vedi {@link Workflow#execFromNode(int)}).
	 *
	 * @param nodeId identificativo salvato del nodo di partenza
	 * @throws IllegalArgumentException se il nodo non esiste
	 */
	public Map<Integer, Map<String, Object>> executeFromNode(int nodeId) throws ValidationException {
		return toSavedIds(workflow.execFromNode(engineId(nodeId)));
	}

	/**
	 * Identificativi salvati dei nodi coinvolti da {@link #executeFromNode(int)}, senza eseguirli.
	 *
	 * @param nodeId identificativo salvato del nodo di partenza
	 * @throws IllegalArgumentException se il nodo non esiste
	 */
	public Set<Integer> getNodesFrom(int nodeId) {
		Set<Integer> involved = workflow.getNodesFrom(engineId(nodeId));

		return engineIds.entrySet().stream()
				.filter(e -> involved.contains(e.getValue()))
				.map(Map.Entry::getKey)
				.collect(Collectors.toUnmodifiableSet());
	}

	private int engineId(int nodeId) {
		Integer engineId = engineIds.get(nodeId);
		if (engineId == null) {
			throw new IllegalArgumentException("Nodo non presente nel flow chart: " + nodeId);
		}
		return engineId;
	}

	private Map<Integer, Map<String, Object>> toSavedIds(Map<Integer, Map<String, Object>> byEngineId) {
		Map<Integer, Map<String, Object>> result = new LinkedHashMap<>();

		for (Map.Entry<Integer, Integer> e : engineIds.entrySet()) {
			Map<String, Object> outputs = byEngineId.get(e.getValue());
			if (outputs != null) {
				result.put(e.getKey(), outputs);
			}
		}
		return result;
	}
}
