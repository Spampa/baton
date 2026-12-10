package it.unibg.baton.persistence.model;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Blocco posizionato in un flow chart.
 *
 * <p>Le costanti sono i parametri inseriti dall'utente (RF-06), con chiave in notazione
 * padre.figlio come nelle {@code Port} del core. I valori ammessi sono {@link String},
 * {@link Boolean} e numeri; i numeri vengono convertiti in {@link BigDecimal}, il tipo usato dai
 * {@code NumericField}.</p>
 *
 * @param id          identificativo del nodo, univoco nel flow chart
 * @param blockType   tipo del blocco registrato nella {@code BlockFactory}
 * @param label       nome scelto dall'utente, {@code null} per usare quello del blocco
 * @param description descrizione scelta dall'utente, {@code null} se assente
 * @param x           posizione orizzontale nell'editor
 * @param y           posizione verticale nell'editor
 * @param constants   parametri costanti del blocco
 */
public record NodeData(int id, String blockType, String label, String description, double x, double y,
		Map<String, Object> constants) {

	public NodeData {
		Checks.nodeId(id, "Node id");
		blockType = Checks.name(blockType, "Block type");
		label = Checks.optional(label);
		description = Checks.optional(description);
		if (!Double.isFinite(x) || !Double.isFinite(y)) {
			throw new IllegalArgumentException("Node position must be finite");
		}
		constants = normalize(constants);
	}

	public NodeData(int id, String blockType, double x, double y) {
		this(id, blockType, null, null, x, y, Map.of());
	}

	public NodeData withPosition(double x, double y) {
		return new NodeData(id, blockType, label, description, x, y, constants);
	}

	public NodeData withLabel(String label) {
		return new NodeData(id, blockType, label, description, x, y, constants);
	}

	public NodeData withDescription(String description) {
		return new NodeData(id, blockType, label, description, x, y, constants);
	}

	public NodeData withConstants(Map<String, Object> constants) {
		return new NodeData(id, blockType, label, description, x, y, constants);
	}

	public NodeData withConstant(String key, Object value) {
		Map<String, Object> copy = new LinkedHashMap<>(constants);
		copy.put(key, value);
		return withConstants(copy);
	}

	private static Map<String, Object> normalize(Map<String, Object> constants) {
		if (constants == null || constants.isEmpty()) {
			return Map.of();
		}

		Map<String, Object> result = new LinkedHashMap<>();
		for (Map.Entry<String, Object> e : constants.entrySet()) {
			String key = Checks.key(e.getKey(), "Constant key");
			result.put(key, normalizeValue(key, e.getValue()));
		}
		return Collections.unmodifiableMap(result);
	}

	private static Object normalizeValue(String key, Object value) {
		return switch (value) {
			case null -> throw new IllegalArgumentException("Constant '%s' must not be null".formatted(key));
			case String s -> s;
			case Boolean b -> b;
			case BigDecimal d -> d;
			case BigInteger i -> new BigDecimal(i);
			case Double d when !Double.isFinite(d) ->
				throw new IllegalArgumentException("Constant '%s' is not a finite number".formatted(key));
			case Float f when !Float.isFinite(f) ->
				throw new IllegalArgumentException("Constant '%s' is not a finite number".formatted(key));
			case Number n -> new BigDecimal(n.toString());
			default -> throw new IllegalArgumentException("Constant '%s' has unsupported type %s"
					.formatted(key, value.getClass().getSimpleName()));
		};
	}
}
