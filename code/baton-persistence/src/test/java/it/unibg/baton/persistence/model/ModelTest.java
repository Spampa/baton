package it.unibg.baton.persistence.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class ModelTest {

	private static FlowChart chart(List<NodeData> nodes, List<Link> links, List<Activation> activations) {
		return new FlowChart(1, 1, "Main", nodes, links, activations, Instant.EPOCH, Instant.EPOCH);
	}

	private static final List<NodeData> TWO_NODES = List.of(
			new NodeData(0, "TriggerBlock", 0, 0),
			new NodeData(1, "OperationalBlock", 0, 0));

	@Test
	void numbersAreNormalizedToBigDecimal() {
		NodeData node = new NodeData(0, "OperationalBlock", 0, 0)
				.withConstant("a", 5)
				.withConstant("b", 2.5)
				.withConstant("c", BigInteger.TEN);

		assertEquals(new BigDecimal("5"), node.constants().get("a"));
		assertEquals(new BigDecimal("2.5"), node.constants().get("b"));
		assertEquals(BigDecimal.TEN, node.constants().get("c"));
	}

	@Test
	void unsupportedConstantsAreRejected() {
		NodeData node = new NodeData(0, "OperationalBlock", 0, 0);
		Map<String, Object> withNull = new HashMap<>();
		withNull.put("a", null);

		assertThrows(IllegalArgumentException.class, () -> node.withConstant("a", new Object()));
		assertThrows(IllegalArgumentException.class, () -> node.withConstant("a", Double.NaN));
		assertThrows(IllegalArgumentException.class, () -> node.withConstants(withNull));
		assertThrows(IllegalArgumentException.class, () -> node.withConstant(" ", "x"));
	}

	@Test
	void constantsAreReadOnly() {
		NodeData node = new NodeData(0, "OperationalBlock", 0, 0).withConstant("a", "x");

		assertThrows(UnsupportedOperationException.class, () -> node.constants().put("b", "y"));
	}

	@Test
	void invalidNodesAreRejected() {
		assertThrows(IllegalArgumentException.class, () -> new NodeData(-1, "TriggerBlock", 0, 0));
		assertThrows(IllegalArgumentException.class, () -> new NodeData(0, " ", 0, 0));
		assertThrows(IllegalArgumentException.class, () -> new NodeData(0, "TriggerBlock", Double.NaN, 0));
	}

	@Test
	void selfLinksAreRejected() {
		assertThrows(IllegalArgumentException.class, () -> new Link(1, "result", 1, "number1"));
		assertThrows(IllegalArgumentException.class, () -> new Activation(1, "then", 1));
	}

	@Test
	void duplicateNodeIdsAreRejected() {
		List<NodeData> nodes = List.of(new NodeData(0, "TriggerBlock", 0, 0), new NodeData(0, "TriggerBlock", 1, 1));

		assertThrows(IllegalArgumentException.class, () -> chart(nodes, List.of(), List.of()));
	}

	@Test
	void linksToMissingNodesAreRejected() {
		assertThrows(IllegalArgumentException.class,
				() -> chart(TWO_NODES, List.of(new Link(0, "out", 5, "in")), List.of()));
		assertThrows(IllegalArgumentException.class,
				() -> chart(TWO_NODES, List.of(), List.of(new Activation(5, "then", 1))));
	}

	@Test
	void inputWithTwoSourcesIsRejected() {
		List<NodeData> nodes = List.of(
				new NodeData(0, "OperationalBlock", 0, 0),
				new NodeData(1, "OperationalBlock", 0, 0),
				new NodeData(2, "OperationalBlock", 0, 0));
		List<Link> links = List.of(new Link(0, "result", 2, "number1"), new Link(1, "result", 2, "number1"));

		assertThrows(IllegalArgumentException.class, () -> chart(nodes, links, List.of()));
	}

	@Test
	void duplicateActivationIsRejected() {
		List<Activation> activations = List.of(new Activation(0, "then", 1), new Activation(0, "else", 1));

		assertThrows(IllegalArgumentException.class, () -> chart(TWO_NODES, List.of(), activations));
	}

	@Test
	void nextNodeIdFollowsHighestId() {
		assertEquals(0, chart(List.of(), List.of(), List.of()).nextNodeId());
		assertEquals(2, chart(TWO_NODES, List.of(), List.of()).nextNodeId());
	}
}
