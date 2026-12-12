package it.unibg.baton.core.engine;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

import it.unibg.baton.core.block.ValidationException;

/**
 * Esegue una singola volta un insieme di nodi rispettando le loro dipendenze.
 * <p>
 * A ogni passata esegue i nodi pronti, cioè quelli le cui sorgenti e i cui attivatori
 * sono già stati eseguiti o saltati. Un nodo pronto viene saltato invece che eseguito
 * se una sua sorgente è stata saltata o se un suo attivatore non ha prodotto l'uscita richiesta;
 * il salto si propaga così lungo il grafo.
 */
class ExecutionEnvironment {
	private final Set<Node> nodes;

	private final Map<Integer, Map<String, Object>> outputs;
	private final Set<Integer> skipped;

	/**
	 * @param nodes nodi da eseguire; l'insieme viene copiato
	 */
	public ExecutionEnvironment(Set<Node> nodes) {
		this.nodes = new HashSet<Node>(nodes);
		this.outputs = new HashMap<Integer, Map<String, Object>>();
		this.skipped = new HashSet<Integer>();
	}

	/**
	 * Esegue o salta tutti i nodi finché non ne rimane nessuno.
	 *
	 * @throws ValidationException se gli input o gli output di un blocco non superano la validazione
	 * @throws IllegalStateException se in una passata nessun nodo è pronto (ciclo o sorgente mancante)
	 */
	public void exec() throws ValidationException {
		while (nodes.size() > 0) {
			boolean progress = false;
			Iterator<Node> it = nodes.iterator();

			while (it.hasNext()) {
				Node n = it.next();
				if (!isReady(n)) {
					continue;
				}

				if (isActive(n)) {
					outputs.put(n.getId(), n.run(resolveInputs(n)));
				} else {
					skipped.add(n.getId());
				}
				it.remove();
				progress = true;
			}

			if (!progress) {
				throw new IllegalStateException("Unresolvable dependencies (cycle?) among nodes: " + nodes);
			}
		}
	}

	private boolean isResolved(int id) {
		return outputs.containsKey(id) || skipped.contains(id);
	}

	private boolean isReady(Node n) {
		return n.getMapper().getInputs().keySet().stream().allMatch(this::isResolved)
				&& n.getMapper().getActivators().keySet().stream().allMatch(this::isResolved);
	}

	// a node runs only if all its inputs ran and every activator exposes the requested exit
	private boolean isActive(Node n) {
		if (n.getMapper().getInputs().keySet().stream().anyMatch(skipped::contains)) {
			return false;
		}

		for (Map.Entry<Integer, String> act : n.getMapper().getActivators().entrySet()) {
			Map<String, Object> produced = outputs.get(act.getKey());

			if (produced == null || !produced.containsKey(act.getValue())) {
				return false;
			}
		}
		return true;
	}

	private Map<String, Object> resolveInputs(Node n) {
		Map<String, Object> in = new HashMap<String, Object>(n.getMapper().getConstants());

		for (Map.Entry<Integer, Map<String, String>> dep : n.getMapper().getInputs().entrySet()) {
			Map<String, Object> produced = outputs.get(dep.getKey());

			for (Map.Entry<String, String> link : dep.getValue().entrySet()) {
				in.put(link.getKey(), produced.get(link.getValue()));
			}
		}
		return in;
	}

	/**
	 * @return copia immutabile degli output dei nodi eseguiti, indicizzati per id del nodo
	 */
	public Map<Integer, Map<String, Object>> getOutputs() {
		return Map.copyOf(outputs);
	}
}
