package it.unibg.baton.core.engine;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import it.unibg.baton.core.block.Block;
import it.unibg.baton.core.block.ValidationException;

public class Workflow {
	private final String name;
	private final Map<Integer, Node> nodes;
	private int nodeCounter = 0;
	
	public Workflow(String name) {
		this.name = name;
		this.nodes = new LinkedHashMap<Integer, Node>();
	}
	
	public int addNode(Block block) {
		Objects.requireNonNull(block, "block must not be null");
		this.nodes.put(nodeCounter, new Node(nodeCounter, block));
		return nodeCounter++;
	}
	
	public void connect(int outId, String key1, int inId, String key2) throws ConnectionException {
		Node out = getNode(outId);
		Node in = getNode(inId);

		if(!out.output(key1) || !in.input(key2)) {
			throw new ConnectionException(out, key1, in, key2);
		}
		
		in.getMapper().setInput(out, key1, key2);
	}
	
	public void setConstant(int nodeId, String key, Object value) throws ConnectionException {
		Node n = getNode(nodeId);

		if(!n.input(key)) {
			throw new ConnectionException(n, key);
		}

		n.getMapper().setConstants(key, value);
	}
	
	public void setActivator(int activatorId, String exitName, int inId) throws ConnectionException {
		Node activator = getNode(activatorId);
		Node in = getNode(inId);
		
		try {
			in.getMapper().setActivation(activator, exitName);
		} catch(IllegalArgumentException e) {
			throw new ConnectionException(activator, exitName, in);
		}
	}
	
	private Node getNode(int id) {
		Node n = this.nodes.get(id);

		if(n == null) {
			throw new NodeNotFoundException(id);
		}

		return n;
	}

	public String getName() {
		return name;
	}

	public Map<Integer, Map<String, Object>> exec() throws ValidationException {
		ExecutionEnvironment env = new ExecutionEnvironment(new HashSet<Node>(nodes.values()));
		env.exec();
		return env.getOutputs();
	}
}
