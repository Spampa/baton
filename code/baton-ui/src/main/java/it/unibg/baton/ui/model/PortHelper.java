package it.unibg.baton.ui.model;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

import it.unibg.baton.core.block.Port;
import it.unibg.baton.core.field.BooleanField;
import it.unibg.baton.core.field.Field;
import it.unibg.baton.core.field.NumericField;
import it.unibg.baton.core.field.SelectField;
import it.unibg.baton.core.field.TextField;

public final class PortHelper {

	// comparatore per ordinare i campi in ordine naturale, considerando il nome e i numeri finali
    public static final Comparator<Field<?>> NATURAL_FIELD_ORDER = Comparator.comparing(
            Field::getName,
            Comparator.comparing(PortHelper::stripTrailingDigits, String.CASE_INSENSITIVE_ORDER)
                      .thenComparingLong(PortHelper::trailingNumber)
    );

    private PortHelper() {}

    public static List<Field<?>> topLevelFields(Port port) {
        return port.getIndex().entrySet().stream()
                .filter(e -> !e.getKey().contains("."))
                .<Field<?>>map(Map.Entry::getValue)
                .sorted(NATURAL_FIELD_ORDER)
                .toList();
    }

    public static boolean areCompatible(Field<?> outputField, Field<?> inputField) {
        if (outputField == null || inputField == null) {
            return false;
        }
        if (inputField instanceof TextField) {
            return true;
        }
        return outputField.getType().equals(inputField.getType());
    }

    public static String typeLabel(Field<?> field) {
        if (field instanceof NumericField) return "Number";
        if (field instanceof TextField)    return "Text";
        if (field instanceof BooleanField) return "Boolean";
        if (field instanceof SelectField)  return "Select";
        return "Unknown";
    }

    public static String pinColorHex(Field<?> field) {
        if (field instanceof NumericField) return "#38bdf8";
        if (field instanceof TextField)    return "#34d399";
        if (field instanceof BooleanField) return "#f59e0b";
        if (field instanceof SelectField)  return "#c084fc";
        return "#94a3b8";
    }
    
    // confronta due stringhe e rimuove eventuali numeri finali per ottenere il nome base

    private static String stripTrailingDigits(String name) {
        int i = name.length();
        while (i > 0 && Character.isDigit(name.charAt(i - 1))) {
            i--;
        }
        return name.substring(0, i);
    }
    
    // estrae il numero finale da una stringa, se presente, altrimenti restituisce -1

    private static long trailingNumber(String name) {
        int i = name.length();
        while (i > 0 && Character.isDigit(name.charAt(i - 1))) {
            i--;
        }
        if (i == name.length()) {
            return -1L;
        }
        try {
            return Long.parseLong(name.substring(i));
        } catch (NumberFormatException e) {
            return -1L;
        }
    }
}