package it.unibg.baton.ui.controller;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

import it.unibg.baton.core.block.ValidationException;
import it.unibg.baton.core.engine.ConnectionException;
import it.unibg.baton.core.engine.Workflow;
import it.unibg.baton.ui.model.EditorConnection;
import it.unibg.baton.ui.model.EditorGraph;
import it.unibg.baton.ui.model.EditorNode;
import javafx.concurrent.Task;

public class WorkflowController {

    public record ExecutionResult(boolean success, String message) {}

    private record WorkflowOutput(Map<EditorNode, Map<String, Object>> byNode) {}

    private final EditorGraph graph;

    public WorkflowController(EditorGraph graph) {
        this.graph = graph;
    }

    public EditorGraph getGraph() {
        return graph;
    }

    public void executeAsync(String workflowName, Consumer<ExecutionResult> onFinished) {
        if (graph.getNodes().isEmpty()) {
            onFinished.accept(new ExecutionResult(false, "Il workflow è vuoto: aggiungi almeno un blocco."));
            return;
        }

        for (EditorNode n : graph.getNodes()) {
            n.setStatus(EditorNode.Status.RUNNING);
            n.setLastError(null);
            n.setLastOutputs(Map.of());
        }

        Task<WorkflowOutput> task = new Task<>() {
            @Override
            protected WorkflowOutput call()
                    throws ConnectionException, ValidationException {

                Workflow workflow = new Workflow(workflowName);
                Map<EditorNode, Integer> engineNodeIds = new HashMap<>();

                for (EditorNode uiNode : graph.getNodes()) {
                    int nodeId = workflow.addNode(uiNode.getBlock());
                    engineNodeIds.put(uiNode, nodeId);

                    for (Map.Entry<String, Object> constant : uiNode.getConstants().entrySet()) {
                        workflow.setConstant(nodeId, constant.getKey(), constant.getValue());
                    }
                }

                for (EditorConnection conn : graph.getConnections()) {
                    int outId = engineNodeIds.get(conn.fromNode());
                    int inId = engineNodeIds.get(conn.toNode());
                    workflow.connect(outId, conn.outKey(), inId, conn.inKey());
                }

                Map<Integer, Map<String, Object>> rawOutputs = workflow.exec();

                Map<EditorNode, Map<String, Object>> mappedOutputs = new HashMap<>();
                for (Map.Entry<EditorNode, Integer> entry : engineNodeIds.entrySet()) {
                    Map<String, Object> out = rawOutputs.getOrDefault(entry.getValue(), Map.of());
                    mappedOutputs.put(entry.getKey(), out);
                }
                return new WorkflowOutput(mappedOutputs);
            }
        };

        task.setOnSucceeded(e -> {
            Map<EditorNode, Map<String, Object>> outputs = task.getValue().byNode();
            for (EditorNode uiNode : graph.getNodes()) {
                uiNode.setLastOutputs(outputs.getOrDefault(uiNode, Map.of()));
                uiNode.setStatus(EditorNode.Status.SUCCESS);
            }
            onFinished.accept(new ExecutionResult(true,
                    "Workflow completato (" + graph.getNodes().size() + " blocchi eseguiti)."));
        });

        task.setOnFailed(e -> {
            Throwable ex = task.getException();
            String msg = ex != null && ex.getMessage() != null
                    ? ex.getMessage()
                    : "Errore sconosciuto durante l'esecuzione.";

            for (EditorNode uiNode : graph.getNodes()) {
                uiNode.setStatus(EditorNode.Status.ERROR);
                uiNode.setLastError(msg);
            }
            onFinished.accept(new ExecutionResult(false, msg));
        });

        Thread runner = new Thread(task, "baton-workflow-runner");
        runner.setDaemon(true);
        runner.start();
    }
}