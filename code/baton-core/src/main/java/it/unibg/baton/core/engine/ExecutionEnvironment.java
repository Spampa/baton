package it.unibg.baton.core.engine;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

import it.unibg.baton.core.block.ValidationException;

class ExecutionEnvironment {
	private final Set<Node> nodes;

	private final Map<Integer, Map<String, Object>> outputs;
	private final Set<Integer> skipped;

	public ExecutionEnvironment(Set<Node> nodes) {
		this.nodes = new HashSet<Node>(nodes);
		this.outputs = new HashMap<Integer, Map<String, Object>>();
		this.skipped = new HashSet<Integer>();
	}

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

	public Map<Integer, Map<String, Object>> getOutputs() {
		return Map.copyOf(outputs);
	}
}
