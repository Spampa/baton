package it.unibg.baton.core.block;

import java.util.List;
import java.util.Map;

import it.unibg.baton.core.field.Option;
import it.unibg.baton.core.field.SelectField;
import it.unibg.baton.core.field.TextField;

public class ParserBlock extends Block {
	private static final String TEXT = "text";
	private static final String FILE = "file";

	private static final TextField textField =
			new TextField("content", "CSV or JSON text to parse", true);
	private static final TextField fileField =
			new TextField("path", "Path of the CSV or JSON file to parse", true);

	private static final Option TEXT_OPTION =
			new Option(TEXT, "Parse CSV or JSON provided directly as text", List.of(textField));
	private static final Option FILE_OPTION =
			new Option(FILE, "Parse CSV or JSON read from a file", List.of(fileField));
	private static final SelectField sourceField =
			new SelectField("source", "Select whether the source is text or a file",
					true, List.of(TEXT_OPTION, FILE_OPTION));

	private static final Option CSV_OPTION = new Option("csv", "Parse a CSV string");
	private static final Option JSON_OPTION = new Option("json", "Parse a JSON string");
	private static final SelectField formatField =
			new SelectField("format", "Format of the input data", true,
					List.of(CSV_OPTION, JSON_OPTION));

    public ParserBlock() {
		super("ParserBlock",
				"This block is intended to parse CSV or JSON from text or a file.",
				List.of(sourceField, formatField),
				List.of());
    }

    @Override
    protected Map<String, Object> exec(Input in) {
		String format = in.getText("format");

		//TODO Manca un parser CSV/JSON e manca un Field capace di dichiarare output Java generici.
		
		throw new UnsupportedOperationException(
				"ParserBlock: manca il supporto per parsare %s e restituire un oggetto Java."
						.formatted(format));
    }
}
