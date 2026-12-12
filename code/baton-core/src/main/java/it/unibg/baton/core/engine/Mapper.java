package it.unibg.baton.core.engine;

import java.util.HashMap;
import java.util.Map;

/**
 * Tiene traccia di tutto ciò che alimenta un nodo: collegamenti in ingresso,
 * valori costanti e attivatori.
 * <p>
 * Ogni collegamento è salvato nel mapper del nodo di <b>destinazione</b>, indicizzato per
 * id del nodo sorgente. Le chiavi di {@link #getInputs()} e {@link #getActivators()} sono
 * quindi le dipendenze del nodo durante l'esecuzione.
 */
class Mapper {
	private Map<Integer, Map<String, String>> inputs;
	private Map<String, Object> constants;
	private Map<Integer, String> activators;

	/**
	 * Crea un mapper senza collegamenti, costanti né attivatori.
	 */
	public Mapper() {
		inputs = new HashMap<Integer, Map<String, String>>();
		constants = new HashMap<String, Object>();
		activators = new HashMap<Integer, String>();
	}

	/**
	 * Collega il campo {@code outKey} del nodo sorgente al campo {@code inKey} di questo nodo.
	 * Se {@code inKey} era già collegato allo stesso nodo sorgente, il collegamento viene sovrascritto.
	 *
	 * @param out nodo sorgente
	 * @param outKey chiave del campo di output del nodo sorgente
	 * @param inKey chiave del campo di input di questo nodo
	 */
	// node -> { inField -> outField }
	public void setInput(Node out, String outKey, String inKey) {
		inputs.computeIfAbsent(out.getId(), id -> new HashMap<String, String>()).put(inKey, outKey);
	}

	/**
	 * Assegna un valore costante a un campo di input, sovrascrivendo l'eventuale valore precedente.
	 *
	 * @param key chiave del campo di input
	 * @param value valore da assegnare
	 */
	public void setConstants(String key, Object value) {
		constants.put(key, value);
	}

	/**
	 * Registra un attivatore per questo nodo.
	 *
	 * @param activator nodo attivatore
	 * @param exitName chiave di output dell'attivatore che abilita questo nodo
	 * @throws IllegalArgumentException se il nodo è già attivato da {@code activator}
	 */
	public void setActivation(Node activator, String exitName) throws IllegalArgumentException {
		if (activators.putIfAbsent(activator.getId(), exitName) != null) {
			throw new IllegalArgumentException("Node already activated activated by this node");
		}
	}

	/**
	 * @return copia immutabile dei collegamenti: id sorgente → { chiave input → chiave output }
	 */
	public Map<Integer, Map<String, String>> getInputs() {
		return Map.copyOf(inputs);
	}

	/**
	 * @return copia immutabile delle costanti: chiave input → valore
	 */
	public Map<String, Object> getConstants() {
		return Map.copyOf(constants);
	}

	/**
	 * @return copia immutabile degli attivatori: id attivatore → chiave di uscita richiesta
	 */
	public Map<Integer, String> getActivators() {
		return Map.copyOf(activators);
	}

	/**
	 * @return numero di nodi sorgente da cui questo nodo riceve dati
	 */
	protected int getDependencies() {
		return inputs.size();
	}

	/**
	 * Rimuove il collegamento di un singolo campo di input. Se era l'ultimo campo collegato
	 * al nodo sorgente, il nodo sorgente smette di essere una dipendenza.
	 *
	 * @param outId id del nodo sorgente
	 * @param inKey chiave del campo di input da scollegare
	 * @throws IllegalArgumentException se {@code inKey} non è collegato a {@code outId}
	 */
	public void removeInput(int outId, String inKey) { // remove single input
		Map<String, String> links = inputs.get(outId);
		if (links == null || links.remove(inKey) == null) {
			throw new IllegalArgumentException("No link on '%s' from node %d".formatted(inKey, outId));
		}
		if (links.isEmpty()) {
			inputs.remove(outId);
		}
	}

	/**
	 * Rimuove tutti i collegamenti e l'eventuale attivazione provenienti dal nodo indicato.
	 * Non fa nulla se il nodo non è una sorgente.
	 *
	 * @param id id del nodo sorgente
	 */
	public void removeSource(int id) { // remove the entire node
		inputs.remove(id);
		activators.remove(id);
	}
}
