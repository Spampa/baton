package it.unibg.baton.persistence;

import java.math.BigDecimal;

/**
 * Conversione dei parametri costanti in coppie (tipo, testo), usata sia dal database
 * ({@code node_constant}) sia dal file di esportazione. Il testo dei numeri è quello di
 * {@link BigDecimal#toString()}, che conserva la scala.
 */
final class ConstantCodec {
	static final String TEXT = "TEXT";
	static final String NUMBER = "NUMBER";
	static final String BOOLEAN = "BOOLEAN";

	private ConstantCodec() {
	}

	static String typeOf(Object value) {
		return switch (value) {
			case String s -> TEXT;
			case BigDecimal d -> NUMBER;
			case Boolean b -> BOOLEAN;
			default -> throw new IllegalArgumentException(
					"Unsupported constant type " + value.getClass().getSimpleName());
		};
	}

	static String encode(Object value) {
		typeOf(value);
		return value.toString();
	}

	static Object decode(String type, String text) {
		if (type == null || text == null) {
			throw new PersistenceException("Constant without type or value");
		}
		try {
			return switch (type) {
				case TEXT -> text;
				case NUMBER -> new BigDecimal(text);
				case BOOLEAN -> switch (text) {
					case "true" -> Boolean.TRUE;
					case "false" -> Boolean.FALSE;
					default -> throw new PersistenceException("Invalid boolean constant '%s'".formatted(text));
				};
				default -> throw new PersistenceException("Unknown constant type " + type);
			};
		} catch (NumberFormatException e) {
			throw new PersistenceException("Invalid numeric constant '%s'".formatted(text), e);
		}
	}
}
