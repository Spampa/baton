package it.unibg.baton.core.engine;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Queue;
import java.util.Set;
import java.util.stream.Collectors;

import it.unibg.baton.core.block.Block;
import it.unibg.baton.core.block.ValidationException;

/**
 * Grafo di esecuzione composto da nodi, ciascuno dei quali incapsula un {@link Block}.
 * <p>
 * È il punto d'ingresso pubblico dell'engine: permette di aggiungere e rimuovere nodi,
 * collegare un campo di output di un nodo a un campo di input di un altro, impostare
 * valori costanti sugli input, definire attivatori e infine eseguire l'intero workflow.
 * <p>
 * Ogni nodo è identificato da un id intero assegnato da {@link #addNode(Block)}. Gli id
 * sono stabili: non vengono mai riutilizzati, nemmeno dopo {@link #removeNode(int)}.
 * <p>
 * Le chiavi dei campi usano la notazione puntata della {@link it.unibg.baton.core.block.Port Port}
 * ({@code padre.opzione.figlio}) per raggiungere i campi annidati delle select.
 */
public class Workflow {
	private final String name;
	private final Map<Integer, Node> nodes;
	private int nodeCounter = 0;

	/**
	 * Crea un workflow vuoto.
	 *
	 * @param name nome del workflow
	 */
	public Workflow(String name) {
		this.name = name;
		this.nodes = new LinkedHashMap<Integer, Node>();
	}

	/**
	 * Aggiunge un nuovo nodo che esegue il blocco indicato.
	 *
	 * @param block blocco da eseguire nel nodo
	 * @return id univoco assegnato al nodo
	 * @throws NullPointerException se {@code block} è {@code null}
	 */
	public int addNode(Block block) {
		Objects.requireNonNull(block, "block must not be null");
		this.nodes.put(nodeCounter, new Node(nodeCounter, block));
		return nodeCounter++;
	}

	/**
	 * Collega un campo di output di un nodo a un campo di input di un altro nodo.
	 * Il nodo di destinazione verrà eseguito solo dopo il nodo sorgente.
	 *
	 * @param outId id del nodo sorgente
	 * @param key1 chiave del campo di output del nodo sorgente
	 * @param inId id del nodo di destinazione
	 * @param key2 chiave del campo di input del nodo di destinazione
	 * @throws ConnectionException se una delle due chiavi non esiste nella rispettiva porta
	 * @throws NodeNotFoundException se uno dei due nodi non esiste
	 */
	public void connect(int outId, String key1, int inId, String key2) throws ConnectionException {
		Node out = getNode(outId);
		Node in = getNode(inId);

		if (!out.output(key1) || !in.input(key2)) {
			throw new ConnectionException(out, key1, in, key2);
		}

		in.getMapper().setInput(out, key1, key2);
	}

	/**
	 * Assegna un valore costante a un campo di input di un nodo.
	 * Se lo stesso campo è anche collegato a un output, prevale il valore del collegamento.
	 *
	 * @param nodeId id del nodo
	 * @param key chiave del campo di input
	 * @param value valore da assegnare; viene validato dalla porta al momento dell'esecuzione
	 * @throws ConnectionException se la chiave non esiste nella porta di input
	 * @throws NodeNotFoundException se il nodo non esiste
	 */
	public void setConstant(int nodeId, String key, Object value) throws ConnectionException {
		Node n = getNode(nodeId);

		if (!n.input(key)) {
			throw new ConnectionException(n, key);
		}

		n.getMapper().setConstants(key, value);
	}

	/**
	 * Rende l'esecuzione di un nodo condizionata a un'uscita di un nodo attivatore.
	 * Il nodo viene eseguito solo se l'attivatore produce in output la chiave {@code exitName};
	 * altrimenti viene saltato insieme ai nodi che dipendono da lui.
	 * Più attivatori sullo stesso nodo sono valutati in AND.
	 *
	 * @param activatorId id del nodo attivatore
	 * @param exitName chiave di output dell'attivatore che abilita il nodo
	 * @param inId id del nodo da attivare
	 * @throws ConnectionException se il nodo è già attivato da questo attivatore
	 * @throws NodeNotFoundException se uno dei due nodi non esiste
	 */
	public void setActivator(int activatorId, String exitName, int inId) throws ConnectionException {
		Node activator = getNode(activatorId);
		Node in = getNode(inId);

		try {
			in.getMapper().setActivation(activator, exitName);
		} catch (IllegalArgumentException e) {
			throw new ConnectionException(activator, exitName, in);
		}
	}

	private Node getNode(int id) {
		Node n = this.nodes.get(id);

		if (n == null) {
			throw new NodeNotFoundException(id);
		}

		return n;
	}

	/**
	 * @return nome del workflow
	 */
	public String getName() {
		return name;
	}

	/**
	 * Esegue tutti i nodi rispettando le dipendenze dei collegamenti e degli attivatori.
	 *
	 * @return output di ogni nodo eseguito, indicizzati per id del nodo; i nodi saltati non compaiono
	 * @throws ValidationException se gli input o gli output di un blocco non superano la validazione
	 * @throws IllegalStateException se le dipendenze non sono risolvibili (ad esempio un ciclo)
	 */
	public Map<Integer, Map<String, Object>> exec() throws ValidationException {
		ExecutionEnvironment env = new ExecutionEnvironment(new HashSet<Node>(nodes.values()));
		env.exec();
		return env.getOutputs();
	}

	/**
	 * Esegue solo la parte di workflow che parte dal nodo indicato: il nodo stesso, i nodi
	 * raggiungibili da esso tramite collegamenti e attivatori, e i nodi a monte
	 * che forniscono dati a questi.
	 * <p>
	 * Il nodo di partenza ignora i propri attivatori; per gli altri nodi vengono ignorati
	 * solo gli attivatori che non fanno parte dell'esecuzione.
	 * Il nodo di partenza viene comunque saltato se una sua sorgente dati viene saltata.
	 *
	 * @param id id del nodo di partenza
	 * @return output di ogni nodo eseguito, indicizzati per id del nodo; i nodi saltati
	 *         o esclusi non compaiono
	 * @throws ValidationException se gli input o gli output di un blocco non superano la validazione
	 * @throws NodeNotFoundException se il nodo non esiste
	 * @throws IllegalStateException se le dipendenze non sono risolvibili (ad esempio un ciclo)
	 */
	public Map<Integer, Map<String, Object>> execFromNode(int id) throws ValidationException {
		Node start = getNode(id);
		ExecutionEnvironment env = new ExecutionEnvironment(collectFrom(start), start);
		env.exec();
		return env.getOutputs();
	}

	/**
	 * Indica quali nodi verrebbero coinvolti da {@link #execFromNode(int)}, senza eseguirli.
	 * Alcuni possono comunque essere saltati durante l'esecuzione.
	 *
	 * @param id id del nodo di partenza
	 * @return id dei nodi coinvolti, compreso quello di partenza
	 * @throws NodeNotFoundException se il nodo non esiste
	 */
	public Set<Integer> getNodesFrom(int id) {
		return collectFrom(getNode(id)).stream().map(Node::getId).collect(Collectors.toUnmodifiableSet());
	}

	private Set<Node> collectFrom(Node start) {
		Set<Node> selected = new HashSet<Node>();
		selected.add(start);

		// forward: nodes that receive data or an activation from a selected node
		Queue<Node> queue = new ArrayDeque<Node>(selected);
		while (!queue.isEmpty()) {
			int current = queue.remove().getId();

			for (Node n : nodes.values()) {
				Mapper m = n.getMapper();
				boolean linked = m.getInputs().containsKey(current) || m.getActivators().containsKey(current);

				if (linked && selected.add(n)) {
					queue.add(n);
				}
			}
		}

		// backward: data sources needed by the selected nodes
		queue.addAll(selected);
		while (!queue.isEmpty()) {
			for (int source : queue.remove().getMapper().getInputs().keySet()) {
				Node n = getNode(source);

				if (selected.add(n)) {
					queue.add(n);
				}
			}
		}
		return selected;
	}

	/**
	 * Rimuove un singolo collegamento creato con {@link #connect(int, String, int, String)}.
	 * Gli altri collegamenti tra gli stessi due nodi restano invariati.
	 *
	 * @param outId id del nodo sorgente
	 * @param key1 chiave del campo di output del nodo sorgente
	 * @param inId id del nodo di destinazione
	 * @param key2 chiave del campo di input del nodo di destinazione
	 * @throws ConnectionException se il campo {@code key2} non è collegato al nodo sorgente
	 * @throws NodeNotFoundException se uno dei due nodi non esiste
	 */
	public void disconnect(int outId, String key1, int inId, String key2) throws ConnectionException {
		Node out = getNode(outId);
		Node in = getNode(inId);
		try {
			in.getMapper().removeInput(outId, key2);
		} catch (IllegalArgumentException e) {
			throw new ConnectionException(out, in, key2);
		}
	}

	/**
	 * Rimuove tutti i collegamenti dal nodo {@code outId} al nodo {@code inId}:
	 * sia i collegamenti tra campi sia l'eventuale attivazione.
	 * Non fa nulla se i due nodi non sono collegati.
	 *
	 * @param outId id del nodo sorgente
	 * @param inId id del nodo di destinazione
	 * @throws NodeNotFoundException se uno dei due nodi non esiste
	 */
	public void disconnect(int outId, int inId) {
		getNode(outId);
		getNode(inId).getMapper().removeSource(outId);
	}

	/**
	 * Rimuove un nodo dal workflow insieme a tutti i suoi collegamenti, in ingresso e in uscita.
	 * L'id rimosso non verrà riassegnato.
	 *
	 * @param id id del nodo da rimuovere
	 * @throws NodeNotFoundException se il nodo non esiste
	 */
	public void removeNode(int id) {
		getNode(id);
		for (int other : nodes.keySet()) {
			disconnect(id, other); // collegamenti in uscita, salvati nei mapper degli altri nodi
		}
		nodes.remove(id); // i collegamenti in ingresso spariscono insieme al suo mapper
	}
}
