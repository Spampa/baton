package it.unibg.baton.persistence;

import java.util.LinkedHashMap;
import java.util.Map;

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
		Map<Integer, Map<String, Object>> byEngineId = workflow.exec();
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
