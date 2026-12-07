package it.unibg.baton.persistence;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import it.unibg.baton.core.block.BlockFactory;
import it.unibg.baton.core.engine.ConnectionException;
import it.unibg.baton.core.engine.Workflow;
import it.unibg.baton.persistence.model.FlowChart;
import it.unibg.baton.persistence.model.Link;
import it.unibg.baton.persistence.model.NodeData;

/**
 * Ricostruisce il {@link Workflow} eseguibile dal {@code baton-engine} a partire da un
 * flow chart salvato. I blocchi vengono ricreati dal loro tipo tramite la {@link BlockFactory}
 * (Design sezione 3.2.1); collegamenti e costanti vengono validati dal core.
 */
public class WorkflowAssembler {
	private final BlockFactory blockFactory;

	public WorkflowAssembler(BlockFactory blockFactory) {
		this.blockFactory = Objects.requireNonNull(blockFactory, "blockFactory must not be null");
	}

	/**
	 * @throws IllegalArgumentException se un nodo usa un tipo di blocco non registrato
	 * @throws ConnectionException      se un collegamento o una costante non corrisponde
	 *                                  ai campi del blocco
	 */
	public AssembledWorkflow assemble(FlowChart flowChart) throws ConnectionException {
		Objects.requireNonNull(flowChart, "flowChart must not be null");

		if (!flowChart.activations().isEmpty()) {
			// TODO collegare a Workflow.setActivator quando feat/RF-06-engine sarà in main
			throw new UnsupportedOperationException(
					"Flow chart '%s' uses activations, not supported by this engine version"
							.formatted(flowChart.name()));
		}

		Workflow workflow = new Workflow(flowChart.name());
		Map<Integer, Integer> engineIds = new LinkedHashMap<>();

		for (NodeData node : flowChart.nodes()) {
			int engineId = workflow.addNode(blockFactory.create(node.blockType()));
			engineIds.put(node.id(), engineId);

			for (Map.Entry<String, Object> constant : node.constants().entrySet()) {
				workflow.setConstant(engineId, constant.getKey(), constant.getValue());
			}
		}

		for (Link link : flowChart.links()) {
			workflow.connect(engineIds.get(link.sourceNode()), link.sourceKey(),
					engineIds.get(link.targetNode()), link.targetKey());
		}

		return new AssembledWorkflow(workflow, engineIds);
	}
}
