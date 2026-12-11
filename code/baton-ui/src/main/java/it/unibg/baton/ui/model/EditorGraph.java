package it.unibg.baton.ui.model;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;

import it.unibg.baton.core.block.Block;
import it.unibg.baton.core.field.Field;

public class EditorGraph {

    private int nextId = 1;
    private final List<EditorNode> nodes = new ArrayList<>();
    private final List<EditorConnection> connections = new ArrayList<>();

    public EditorNode addNode(Block block, double x, double y) {
        EditorNode node = new EditorNode(nextId++, block, x, y);
        nodes.add(node);
        return node;
    }
    
    public EditorNode addNodeWithId(int id, Block block, double x, double y) {
        EditorNode node = new EditorNode(id, block, x, y);
        nodes.add(node);
        if (id >= nextId) {
            nextId = id + 1;
        }
        return node;
    }

    public void removeNode(EditorNode node) {
        nodes.remove(node);
        connections.removeIf(c -> c.involves(node));
    }

    public EditorConnection connect(EditorNode from, String outKey, EditorNode to, String inKey) {
        if (from.equals(to)) {
            throw new IllegalArgumentException("Non puoi collegare un blocco a se stesso.");
        }

        Field<?> outField = from.getBlock().getOutputPort().getIndex().get(outKey);
        Field<?> inField = to.getBlock().getInputPort().getIndex().get(inKey);

        if (outField == null || inField == null) {
            throw new IllegalArgumentException("Porta di input o output non valida.");
        }
        if (!PortHelper.areCompatible(outField, inField)) {
            throw new IllegalArgumentException(
                    "Porte incompatibili: '%s' (%s) non può collegarsi a '%s' (%s)."
                            .formatted(outKey, PortHelper.typeLabel(outField),
                                    inKey, PortHelper.typeLabel(inField)));
        }
        if (wouldCreateCycle(from, to)) {
            throw new IllegalArgumentException(
                    "Questo collegamento creerebbe un ciclo tra i blocchi.");
        }

        // Un campo di input accetta un solo collegamento: sostituisce l'eventuale precedente
        connections.removeIf(c -> c.targets(to, inKey));
        to.removeConstant(inKey);

        EditorConnection conn = new EditorConnection(from, outKey, to, inKey);
        connections.add(conn);
        return conn;
    }

    public EditorConnection connectActivator(EditorNode from, String outKey, EditorNode to) {
        if (from.equals(to)) {
            throw new IllegalArgumentException("Non puoi attivare un blocco con se stesso.");
        }
        if (!from.getBlock().output(outKey)) {
            throw new IllegalArgumentException("Uscita di attivazione non valida: " + outKey);
        }
        if (wouldCreateCycle(from, to)) {
            throw new IllegalArgumentException(
                    "Questo collegamento di attivazione creerebbe un ciclo tra i blocchi.");
        }

        // Il motore consente un solo arco di attivazione dalla stessa sorgente verso lo stesso nodo
        connections.removeIf(c -> c.isActivator()
                && c.fromNode().equals(from)
                && c.toNode().equals(to));

        EditorConnection conn = EditorConnection.activator(from, outKey, to);
        connections.add(conn);
        return conn;
    }

    public void disconnect(EditorConnection connection) {
        connections.remove(connection);
    }

    public void removeIncomingConnectionsWithPrefix(EditorNode node, String prefix) {
        connections.removeIf(c -> c.isData()
                && c.toNode().equals(node)
                && c.inKey().startsWith(prefix));
    }

    public Optional<EditorConnection> findIncomingConnection(EditorNode node, String inKey) {
        return connections.stream()
                .filter(c -> c.targets(node, inKey))
                .findFirst();
    }

    public List<EditorConnection> findIncomingActivators(EditorNode node) {
        return connections.stream()
                .filter(c -> c.activates(node))
                .toList();
    }

    public void clear() {
        nodes.clear();
        connections.clear();
        nextId = 1;
    }

    public List<EditorNode> getNodes() {
        return Collections.unmodifiableList(nodes);
    }

    public List<EditorConnection> getConnections() {
        return Collections.unmodifiableList(connections);
    }

    private boolean wouldCreateCycle(EditorNode from, EditorNode to) {
        // Attraversa sia connessioni dati sia attivatori, perché entrambi sono dipendenze nel motore
        Set<EditorNode> visited = new HashSet<>();
        Queue<EditorNode> queue = new ArrayDeque<>();
        queue.add(to);
        visited.add(to);

        while (!queue.isEmpty()) {
            EditorNode curr = queue.poll();
            if (curr.equals(from)) {
                return true;
            }
            for (EditorConnection c : connections) {
                if (c.fromNode().equals(curr) && visited.add(c.toNode())) {
                    queue.add(c.toNode());
                }
            }
        }
        return false;
    }
}