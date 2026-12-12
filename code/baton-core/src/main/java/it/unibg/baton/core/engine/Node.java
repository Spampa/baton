package it.unibg.baton.core.engine;

import java.util.Map;

import it.unibg.baton.core.block.Block;
import it.unibg.baton.core.block.ValidationException;

/**
 * Istanza di un {@link Block} all'interno di un {@link Workflow}.
 * <p>
 * Associa al blocco un id univoco nel workflow e un {@link Mapper} che descrive
 * da dove arrivano i suoi input.
 */
class Node {
	private final int id;
	private final Block block;
	private final Mapper mapper;

	/**
	 * Crea un nodo senza collegamenti.
	 *
	 * @param id id univoco del nodo nel workflow
	 * @param block blocco eseguito dal nodo
	 */
	public Node(int id, Block block) {
		this.block = block;
		this.id = id;
		this.mapper = new Mapper();
	}

	/**
	 * @return mapper con i collegamenti in ingresso, le costanti e gli attivatori del nodo
	 */
	public Mapper getMapper() {
		return mapper;
	}

	/**
	 * @param key chiave in notazione puntata
	 * @return {@code true} se la porta di input del blocco contiene la chiave
	 */
	public boolean input(String key) {
		return block.input(key);
	}

	/**
	 * @param key chiave in notazione puntata
	 * @return {@code true} se la porta di output del blocco contiene la chiave
	 */
	public boolean output(String key) {
		return block.output(key);
	}

	/**
	 * @return id del nodo
	 */
	public int getId() {
		return this.id;
	}

	/**
	 * @return blocco eseguito dal nodo
	 */
	public Block getBlock() {
		return block;
	}

	/**
	 * @return numero di nodi sorgente da cui il nodo riceve dati
	 */
	public int getDependencies() {
		return mapper.getDependencies();
	}

	/**
	 * Esegue il blocco con gli input già risolti.
	 *
	 * @param inputs valori di input indicizzati per chiave in notazione puntata
	 * @return output validati del blocco
	 * @throws ValidationException se input o output non superano la validazione delle porte
	 */
	public Map<String, Object> run(Map<String, Object> inputs) throws ValidationException {
		return block.run(inputs);
	}

	@Override
	public String toString() {
		return block.getName() + ":node-" + id;
	}
}
