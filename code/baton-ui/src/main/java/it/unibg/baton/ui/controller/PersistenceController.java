package it.unibg.baton.ui.controller;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import it.unibg.baton.core.block.Block;
import it.unibg.baton.core.block.BlockFactory;
import it.unibg.baton.core.engine.ConnectionException;
import it.unibg.baton.persistence.AssembledWorkflow;
import it.unibg.baton.persistence.DatabaseManager;
import it.unibg.baton.persistence.FlowChartRepository;
import it.unibg.baton.persistence.PersistenceException;
import it.unibg.baton.persistence.ProjectExchange;
import it.unibg.baton.persistence.ProjectRepository;
import it.unibg.baton.persistence.WorkflowAssembler;
import it.unibg.baton.persistence.model.Activation;
import it.unibg.baton.persistence.model.FlowChart;
import it.unibg.baton.persistence.model.Link;
import it.unibg.baton.persistence.model.NodeData;
import it.unibg.baton.persistence.model.Project;
import it.unibg.baton.ui.model.EditorConnection;
import it.unibg.baton.ui.model.EditorGraph;
import it.unibg.baton.ui.model.EditorNode;

public class PersistenceController {

    private final BlockFactory blockFactory;
    private final ProjectRepository projectRepo;
    private final FlowChartRepository flowChartRepo;
    private final ProjectExchange projectExchange;
    private final WorkflowAssembler assembler;

    private Project currentProject;
    private FlowChart currentFlowChart;
    private FlowChart savedGraph;

    public PersistenceController(BlockFactory blockFactory) {
        this.blockFactory = Objects.requireNonNull(blockFactory, "blockFactory must not be null");
        this.assembler = new WorkflowAssembler(blockFactory);
        DatabaseManager db = DatabaseManager.getInstance();
        this.projectRepo = new ProjectRepository(db);
        this.flowChartRepo = new FlowChartRepository(db);
        this.projectExchange = new ProjectExchange(db);
    }

    public Project getCurrentProject() {
        return currentProject;
    }

    public FlowChart getCurrentFlowChart() {
        return currentFlowChart;
    }

    /** Segna lo stato attuale del grafo come salvato: le modifiche successive risultano da salvare. */
    public void markSaved(EditorGraph graph) {
        savedGraph = toFlowChart(currentFlowChart, graph);
    }

    public boolean hasUnsavedChanges(EditorGraph graph) {
        if (currentFlowChart == null || savedGraph == null) {
            return false;
        }
        FlowChart current = toFlowChart(currentFlowChart, graph);
        return !current.nodes().equals(savedGraph.nodes())
                || !current.links().equals(savedGraph.links())
                || !current.activations().equals(savedGraph.activations());
    }

    // --- Progetti ---

    public List<Project> listProjects() {
        return projectRepo.findAll();
    }

    public Project createProject(String name, String description) {
        return projectRepo.create(name, description);
    }

    public Project updateProject(Project project, String newName, String newDescription) {
        Project updated = projectRepo.update(project.withName(newName).withDescription(newDescription));
        if (currentProject != null && currentProject.id() == updated.id()) {
            currentProject = updated;
        }
        return updated;
    }

    public void deleteProject(long projectId) {
        projectRepo.delete(projectId);
        if (currentProject != null && currentProject.id() == projectId) {
            currentProject = null;
            currentFlowChart = null;
        }
    }

    // --- FlowChart ---

    public List<FlowChart> listFlowCharts(long projectId) {
        return flowChartRepo.findByProject(projectId);
    }

    public FlowChart createEmptyFlowChart(long projectId, String name) {
        return flowChartRepo.create(projectId, name);
    }

    public FlowChart renameFlowChart(FlowChart flowChart, String newName) {
        FlowChart saved = flowChartRepo.save(flowChart.withName(newName));
        if (currentFlowChart != null && currentFlowChart.id() == saved.id()) {
            currentFlowChart = saved;
        }
        return saved;
    }

    public void deleteFlowChart(long flowChartId) {
        flowChartRepo.delete(flowChartId);
        if (currentFlowChart != null && currentFlowChart.id() == flowChartId) {
            currentFlowChart = null;
        }
    }

    // --- Salvataggio & Caricamento grafo ---

    public FlowChart saveCurrentGraph(EditorGraph graph) {
        if (currentFlowChart == null) {
            throw new IllegalStateException("Nessun flow aperto: aprine uno da un progetto.");
        }
        FlowChart updated = toFlowChart(currentFlowChart, graph);
        currentFlowChart = flowChartRepo.save(updated);
        markSaved(graph);
        currentProject = projectRepo.findById(currentFlowChart.projectId()).orElse(currentProject);
        return currentFlowChart;
    }

    public FlowChart saveGraphAs(long projectId, String flowChartName, EditorGraph graph) {
        FlowChart created = flowChartRepo.create(projectId, flowChartName);
        FlowChart populated = toFlowChart(created, graph);
        currentFlowChart = flowChartRepo.save(populated);
        markSaved(graph);
        currentProject = projectRepo.findById(projectId).orElse(null);
        return currentFlowChart;
    }

    public FlowChart loadFlowChart(long flowChartId, EditorGraph targetGraph) {
        FlowChart fc = flowChartRepo.findById(flowChartId)
                .orElseThrow(() -> new PersistenceException("Flow chart non trovato (id=" + flowChartId + ")"));

        targetGraph.clear();
        Map<Integer, EditorNode> nodesById = new HashMap<>();

        try {
            // 1. Ricrea tutti i blocchi con posizione, titolo personalizzato e costanti
            for (NodeData nd : fc.nodes()) {
                Block block = blockFactory.create(nd.blockType());
                EditorNode uiNode = targetGraph.addNodeWithId(nd.id(), block, nd.x(), nd.y());
                if (nd.label() != null && !nd.label().isBlank()) {
                    uiNode.setCustomTitle(nd.label());
                }
                for (Map.Entry<String, Object> c : nd.constants().entrySet()) {
                    uiNode.setConstant(c.getKey(), c.getValue());
                }
                nodesById.put(nd.id(), uiNode);
            }

            // 2. Ricrea i collegamenti dati
            for (Link link : fc.links()) {
                EditorNode from = nodesById.get(link.sourceNode());
                EditorNode to = nodesById.get(link.targetNode());
                if (from != null && to != null) {
                    targetGraph.connect(from, link.sourceKey(), to, link.targetKey());
                }
            }

            // 3. Ricrea le attivazioni
            for (Activation act : fc.activations()) {
                EditorNode from = nodesById.get(act.activatorNode());
                EditorNode to = nodesById.get(act.targetNode());
                if (from != null && to != null) {
                    targetGraph.connectActivator(from, act.exitName(), to);
                }
            }
        } catch (RuntimeException ex) {
            targetGraph.clear();
            throw new PersistenceException("Errore durante il caricamento del flow chart: " + ex.getMessage(), ex);
        }

        currentFlowChart = fc;
        currentProject = projectRepo.findById(fc.projectId()).orElse(null);
        return fc;
    }

    /** Workflow eseguibile dal grafo così com'è nell'editor, comprese le modifiche non salvate. */
    public AssembledWorkflow assemble(EditorGraph graph) throws ConnectionException {
        if (currentFlowChart == null) {
            throw new IllegalStateException("Nessun flow aperto: aprine uno da un progetto.");
        }
        return assembler.assemble(toFlowChart(currentFlowChart, graph));
    }

    // --- Export / Import JSON (RF-09) ---

    public void exportProject(long projectId, Path target) {
        projectExchange.exportProject(projectId, target);
    }

    public Project importProject(Path source) {
        return projectExchange.importProject(source);
    }

    public void shutdown() {
        DatabaseManager.shutdown();
    }

    private FlowChart toFlowChart(FlowChart base, EditorGraph graph) {
        List<NodeData> nodes = new ArrayList<>();
        for (EditorNode uiNode : graph.getNodes()) {
            String blockType = blockFactory.typeOf(uiNode.getBlock());
            String customLabel = uiNode.getCustomTitle();
            if (customLabel != null && customLabel.equals(uiNode.getBlock().getName())) {
                customLabel = null;
            }
            nodes.add(new NodeData(
                    uiNode.getId(),
                    blockType,
                    customLabel,
                    null,
                    uiNode.getX(),
                    uiNode.getY(),
                    uiNode.getConstants()
            ));
        }

        List<Link> links = new ArrayList<>();
        List<Activation> activations = new ArrayList<>();
        for (EditorConnection conn : graph.getConnections()) {
            if (conn.isActivator()) {
                activations.add(new Activation(
                        conn.fromNode().getId(),
                        conn.outKey(),
                        conn.toNode().getId()
                ));
            } else {
                links.add(new Link(
                        conn.fromNode().getId(),
                        conn.outKey(),
                        conn.toNode().getId(),
                        conn.inKey()
                ));
            }
        }

        return base.withGraph(nodes, links, activations);
    }
}
