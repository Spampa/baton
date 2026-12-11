package it.unibg.baton.ui.controller;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Queue;
import java.util.Set;

import it.unibg.baton.core.block.TriggerBlock;
import it.unibg.baton.core.block.ValidationException;
import it.unibg.baton.core.engine.ConnectionException;
import it.unibg.baton.core.engine.Workflow;
import it.unibg.baton.ui.model.EditorConnection;
import it.unibg.baton.ui.model.EditorGraph;
import it.unibg.baton.ui.model.EditorNode;
import javafx.concurrent.Task;

public class WorkflowController {

    public record ExecutionResult(boolean success, String message) {}

    private record WorkflowOutput(Map<EditorNode, Map<String, Object>> executedOutputs) {}

    private final EditorGraph graph;

    public WorkflowController(EditorGraph graph) {
        this.graph = graph;
    }

    public EditorGraph getGraph() {
        return graph;
    }
    
    public boolean hasManualTrigger() {
        return graph.getNodes().stream()
                .anyMatch(node -> node.getBlock() instanceof TriggerBlock);
    }
    
    public boolean hasConnectedManualTrigger() {
        return graph.getConnections().stream()
                .anyMatch(conn -> conn.fromNode().getBlock() instanceof TriggerBlock
                        && !conn.fromNode().equals(conn.toNode()));
    }

    private Set<EditorNode> findExecutableNodes() {
        Set<EditorNode> executable = new HashSet<>();
        Queue<EditorNode> forwardQueue = new ArrayDeque<>();

        for (EditorNode node : graph.getNodes()) {
            if (node.getBlock() instanceof TriggerBlock) {
                executable.add(node);
                forwardQueue.add(node);
            }
        }

        // 1. Catena in avanti a partire dai Trigger (attivatori e dati)
        while (!forwardQueue.isEmpty()) {
            EditorNode current = forwardQueue.poll();
            for (EditorConnection conn : graph.getConnections()) {
                if (conn.fromNode().equals(current) && executable.add(conn.toNode())) {
                    forwardQueue.add(conn.toNode());
                }
            }
        }

        // 2. Dipendenze dati a monte necessarie ai blocchi raggiunti
        Queue<EditorNode> dataQueue = new ArrayDeque<>(executable);
        while (!dataQueue.isEmpty()) {
            EditorNode current = dataQueue.poll();
            for (EditorConnection conn : graph.getConnections()) {
                if (!conn.isActivator()
                        && conn.toNode().equals(current)
                        && executable.add(conn.fromNode())) {
                    dataQueue.add(conn.fromNode());
                }
            }
        }

        return executable;
    }

    public void executeAsync(String workflowName, Consumer<ExecutionResult> onFinished) {
        if (graph.getNodes().isEmpty()) {
            onFinished.accept(new ExecutionResult(false, "Il workflow è vuoto: aggiungi almeno un Trigger manuale."));
            return;
        }

        if (!hasManualTrigger()) {
            onFinished.accept(new ExecutionResult(false,
                    "Senza un Trigger manuale il workflow non può partire."));
            return;
        }

        if (!hasConnectedManualTrigger()) {
            onFinished.accept(new ExecutionResult(false,
                    "Il Trigger manuale non è collegato ad alcun blocco."));
            return;
        }

        Set<EditorNode> executableNodes = findExecutableNodes();

        for (EditorNode n : graph.getNodes()) {
            n.setLastError(null);
            n.setLastOutputs(Map.of());
            n.setStatus(executableNodes.contains(n)
                    ? EditorNode.Status.RUNNING
                    : EditorNode.Status.SKIPPED);
        }

        Task<WorkflowOutput> task = new Task<>() {
            @Override
            protected WorkflowOutput call()
                    throws ConnectionException, ValidationException {

                Workflow workflow = new Workflow(workflowName);
                Map<EditorNode, Integer> engineNodeIds = new HashMap<>();

                for (EditorNode uiNode : graph.getNodes()) {
                    if (!executableNodes.contains(uiNode)) {
                        continue;
                    }
                    int nodeId = workflow.addNode(uiNode.getBlock());
                    engineNodeIds.put(uiNode, nodeId);

                    for (Map.Entry<String, Object> constant : uiNode.getConstants().entrySet()) {
                        workflow.setConstant(nodeId, constant.getKey(), constant.getValue());
                    }
                }

                for (EditorConnection conn : graph.getConnections()) {
                    Integer outId = engineNodeIds.get(conn.fromNode());
                    Integer inId = engineNodeIds.get(conn.toNode());
                    if (outId == null || inId == null) {
                        continue;
                    }
                    if (conn.isActivator()) {
                        workflow.setActivator(outId, conn.outKey(), inId);
                    } else {
                        workflow.connect(outId, conn.outKey(), inId, conn.inKey());
                    }
                }

                Map<Integer, Map<String, Object>> rawOutputs = workflow.exec();

                Map<EditorNode, Map<String, Object>> mappedOutputs = new HashMap<>();
                for (Map.Entry<EditorNode, Integer> entry : engineNodeIds.entrySet()) {
                    if (rawOutputs.containsKey(entry.getValue())) {
                        Map<String, Object> out = rawOutputs.get(entry.getValue());
                        mappedOutputs.put(entry.getKey(), out != null ? out : Map.of());
                    }
                }
                return new WorkflowOutput(mappedOutputs);
            }
        };

        task.setOnSucceeded(e -> {
            Map<EditorNode, Map<String, Object>> outputs = task.getValue().executedOutputs();
            int executedCount = 0;
            int skippedCount = 0;

            for (EditorNode uiNode : graph.getNodes()) {
                if (outputs.containsKey(uiNode)) {
                    uiNode.setLastOutputs(outputs.get(uiNode));
                    uiNode.setStatus(EditorNode.Status.SUCCESS);
                    executedCount++;
                } else {
                    uiNode.setLastOutputs(Map.of());
                    uiNode.setStatus(EditorNode.Status.SKIPPED);
                    skippedCount++;
                }
            }

            String summary = skippedCount > 0
                    ? "Workflow completato (%d eseguiti, %d saltati).".formatted(executedCount, skippedCount)
                    : "Workflow completato (%d blocchi eseguiti).".formatted(executedCount);
            onFinished.accept(new ExecutionResult(true, summary));
        });

        task.setOnFailed(e -> {
            Throwable ex = task.getException();
            String msg = ex != null && ex.getMessage() != null
                    ? ex.getMessage()
                    : "Errore sconosciuto durante l'esecuzione.";

            for (EditorNode uiNode : graph.getNodes()) {
                if (executableNodes.contains(uiNode)) {
                    uiNode.setStatus(EditorNode.Status.ERROR);
                    uiNode.setLastError(msg);
                }
            }
            onFinished.accept(new ExecutionResult(false, msg));
        });

        Thread runner = new Thread(task, "baton-workflow-runner");
        runner.setDaemon(true);
        runner.start();
    }
    
    
}