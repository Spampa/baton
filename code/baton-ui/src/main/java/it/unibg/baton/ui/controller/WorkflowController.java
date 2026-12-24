package it.unibg.baton.ui.controller;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import it.unibg.baton.core.block.TriggerBlock;
import it.unibg.baton.core.block.ValidationException;
import it.unibg.baton.core.engine.ConnectionException;
import it.unibg.baton.persistence.AssembledWorkflow;
import it.unibg.baton.ui.model.EditorGraph;
import it.unibg.baton.ui.model.EditorNode;
import javafx.concurrent.Task;

public class WorkflowController {

    public record ExecutionResult(boolean success, String message) {}

    private final EditorGraph graph;
    private final PersistenceController persistence;

    public WorkflowController(EditorGraph graph, PersistenceController persistence) {
        this.graph = graph;
        this.persistence = persistence;
    }

    public EditorGraph getGraph() {
        return graph;
    }
    
    public boolean hasManualTrigger() {
        return graph.getNodes().stream()
                .anyMatch(node -> node.getBlock() instanceof TriggerBlock);
    }
    
    /** Trigger manuali collegati ad almeno un blocco: i possibili punti di partenza. */
    public List<EditorNode> getConnectedTriggers() {
        return graph.getNodes().stream()
                .filter(node -> node.getBlock() instanceof TriggerBlock)
                .filter(node -> graph.getConnections().stream()
                        .anyMatch(conn -> conn.fromNode().equals(node)))
                .toList();
    }

    /** Esegue il workflow a partire dal nodo indicato; quali blocchi coinvolgere lo decide il core. */
    public void executeAsync(EditorNode start, Consumer<ExecutionResult> onFinished) {
        for (EditorNode n : graph.getNodes()) {
            n.setLastError(null);
            n.setLastOutputs(Map.of());
            n.setStatus(EditorNode.Status.IDLE);
        }

        AssembledWorkflow workflow;
        try {
            workflow = persistence.assemble(graph);
        } catch (ConnectionException | RuntimeException ex) {
            onFinished.accept(new ExecutionResult(false, ex.getMessage()));
            return;
        }

        Set<Integer> involvedIds = workflow.getNodesFrom(start.getId());
        for (EditorNode n : graph.getNodes()) {
            n.setStatus(involvedIds.contains(n.getId())
                    ? EditorNode.Status.RUNNING
                    : EditorNode.Status.SKIPPED);
        }

        Task<Map<Integer, Map<String, Object>>> task = new Task<>() {
            @Override
            protected Map<Integer, Map<String, Object>> call() throws ValidationException {
                return workflow.executeFromNode(start.getId());
            }
        };

        task.setOnSucceeded(e -> {
            Map<Integer, Map<String, Object>> outputs = task.getValue();
            int executedCount = 0;
            int skippedCount = 0;

            for (EditorNode uiNode : graph.getNodes()) {
                if (outputs.containsKey(uiNode.getId())) {
                    uiNode.setLastOutputs(outputs.get(uiNode.getId()));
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
                if (involvedIds.contains(uiNode.getId())) {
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
