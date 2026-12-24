package it.unibg.baton.core.block;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import it.unibg.baton.core.field.BooleanField;
import it.unibg.baton.core.field.Field;
import it.unibg.baton.core.field.NumericField;
import it.unibg.baton.core.field.Option;
import it.unibg.baton.core.field.SelectField;
import it.unibg.baton.core.field.TextField;

public class ConditionBlock extends Block {
	
	// output
	
	private static final String THEN_OUTPUT = "then";
	private static final String ELSE_OUTPUT = "else";
	
	//tipo di confronto
	private static final String NUMERIC = "numeric";
	private static final String STRING = "string";
	private static final String EXISTS = "exists";

	//operatori per confronto numerico
	private static final String EQ = "==";
	private static final String GTN = ">";
	private static final String LTN = "<";
	private static final String GTEN = ">=";
	private static final String LTEN = "<=";
	private static final String NEQN = "<>";

	//operatori per confronto stringhe
	private static final String EQUALS = "equals";
	private static final String GT = "greaterThan";
	private static final String LT = "lessThan";
	private static final String GTE = "greaterThanOrEqual";
	private static final String LTE = "lessThanOrEqual";
	private static final String NEQ = "notEquals";

	//campi
	private static final String FIRST_VALUE = "firstValue";
	private static final String SECOND_VALUE = "secondValue";
	private static final String OPERATION = "operation";
	private static final String VALUE = "value";

	
	//creo lista di opzioni per confronto numerico e stringhe
	private static final List<Option> numericOperations = List.of(
			new Option(EQ, "Equals"),
			new Option(GTN, "Greater than"),
			new Option(LTN, "Less than"),
			new Option(GTEN, "Greater than or equal"),
			new Option(LTEN, "Less than or equal"),
			new Option(NEQN, "Not equals")
	);

	private static final List<Option> stringOperations = List.of(
			new Option(EQUALS, "Equals"),
			new Option(GT, "Greater than"),
			new Option(LT, "Less than"),
			new Option(GTE, "Greater than or equal"),
			new Option(LTE, "Less than or equal"),
			new Option(NEQ, "Not equals")
	);
	
	
	private static final SelectField numericOperationField =
			new SelectField(OPERATION, "Select the numeric comparison to perform", true, numericOperations);
	private static final SelectField stringOperationField =
			new SelectField(OPERATION, "Select the string comparison to perform", true, stringOperations);

	private static final List<Field<?>> numericFields = List.of(
			new NumericField(FIRST_VALUE, "First number to compare", true),
			new NumericField(SECOND_VALUE, "Second number to compare", true),
			numericOperationField
	);
	private static final List<Field<?>> stringFields = List.of(
			new TextField(FIRST_VALUE, "First string to compare", true),
			new TextField(SECOND_VALUE, "Second string to compare", true),
			stringOperationField
	);
	// facoltativo: se il valore manca il blocco deve comunque essere eseguito ed uscire da else
	private static final List<Field<?>> existsFields = List.of(
			new TextField(VALUE, "Value to check, of any type", false)
	);

	private static final SelectField valueTypeField = new SelectField(
			"valueType",
			"Choose whether to compare numbers, compare strings or check that a value exists",
			true,
			List.of(
					new Option(NUMERIC, "Compare two numbers", numericFields),
					new Option(STRING, "Compare two strings", stringFields),
					new Option(EXISTS, "Check that a value exists", existsFields)
			)
	);

	private static final BooleanField thenOutputField =
			new BooleanField(THEN_OUTPUT, "Condition evaluated to true", false);
	private static final BooleanField elseOutputField =
			new BooleanField(ELSE_OUTPUT, "Condition evaluated to false", false);

	public ConditionBlock() {
		super(
				"ConditionBlock",
				"Compares two numeric or string values using the selected operator, or checks that a value exists.",
				List.of(valueTypeField),
				List.of(thenOutputField, elseOutputField)
		);
	}

	@Override
	protected Map<String, Object> exec(Input in) {
		
		String valueType = in.getText("valueType"); // prendo il tipo di confronto (numerico, stringa o esistenza)
		String prefix = "valueType." + valueType + ".";
		boolean condition; // variabile booleana che indica se la condizione è vera o falsa

		if (EXISTS.equals(valueType)) { // nessun operatore: conta solo se il valore è presente
			condition = in.getText(prefix + VALUE) != null;
		} else if (NUMERIC.equals(valueType)) { // se il tipo di confronto è numerico, prendo i valori numerici da confrontare
			BigDecimal first = in.getNumeric(prefix + FIRST_VALUE); 
			BigDecimal second = in.getNumeric(prefix + SECOND_VALUE);
			String operation = in.getText(prefix + OPERATION); // prendo l'operatore selezionato per il confronto
			condition = compareNumbers(first.compareTo(second), operation); // confronto i due valori numerici usando l'operatore selezionato
		} else {
			String first = in.getText(prefix + FIRST_VALUE);
			String second = in.getText(prefix + SECOND_VALUE);
			String operation = in.getText(prefix + OPERATION);
			condition = compareStrings(first, second, operation); // confronto i due valori stringa usando l'operatore selezionato
		}

		return Map.of(condition ? THEN_OUTPUT : ELSE_OUTPUT, true); // ritorno un map con la chiave THEN_OUTPUT se la condizione è vera, altrimenti ELSE_OUTPUT
	}

	private boolean compareNumbers(int comparison, String operation) {
		return switch (operation) {
			case EQ -> comparison == 0;
			case GTN -> comparison > 0;
			case LTN -> comparison < 0;
			case GTEN -> comparison >= 0;
			case LTEN -> comparison <= 0;
			case NEQN -> comparison != 0;
			default -> throw new IllegalStateException("unexpected numeric comparison");
		};
	}

	private boolean compareStrings(String first, String second, String operation) {
		return switch (operation) {
			case EQUALS -> first.equals(second);
			case GT -> first.compareTo(second) > 0;
			case LT -> first.compareTo(second) < 0;
			case GTE -> first.compareTo(second) >= 0;
			case LTE -> first.compareTo(second) <= 0;
			case NEQ -> !first.equals(second);
			default -> throw new IllegalStateException("unexpected string comparison");
		};
	}
}