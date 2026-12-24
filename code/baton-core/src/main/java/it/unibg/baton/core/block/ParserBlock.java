package it.unibg.baton.core.block;

import java.util.List;
import java.util.Map;

import it.unibg.baton.core.field.FieldParseException;
import it.unibg.baton.core.field.NumericField;
import it.unibg.baton.core.field.TextField;

/** Converte un testo in numero; se il testo manca o non è un numero non produce uscite. */
public class ParserBlock extends Block {

	private static final String VALUE = "value";
	private static final String NUMBER = "number";

	// facoltativo: un testo mancante non è un errore, semplicemente non produce uscite
	private static final TextField valueField =
			new TextField(VALUE, "Text to convert to a number", false);
	private static final NumericField numberField =
			new NumericField(NUMBER, "Converted number (omitted if the text is not a number)", false);

	public ParserBlock() {
		super(
				"ParserBlock",
				"Converts text to a number. If the text is not a number, no output is produced.",
				List.of(valueField),
				List.of(numberField)
		);
	}

	@Override
	protected Map<String, Object> exec(Input in) {
		String value = in.getText(VALUE);
		if (value == null) {
			return Map.of();
		}

		try {
			return Map.of(NUMBER, numberField.parse(value));
		} catch (FieldParseException e) {
			return Map.of();
		}
	}
}
