package it.unibg.baton.ui.model;

import java.util.ArrayList;
import java.util.Collections;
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

    public static final String ACTIVATOR_COLOR_HEX = "#f59e0b";

    public record PortEntry(String key, Field<?> field, int depth) {}

    // Comparatore per ordinare i campi in ordine naturale, considerando il nome e i numeri finali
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

    /**
     * Restituisce tutti i campi di input attualmente attivi per il nodo,
     * includendo i sotto-campi annidati dell'opzione selezionata nei SelectField.
     */
    public static List<PortEntry> activeInputEntries(EditorNode node) {
        List<PortEntry> result = new ArrayList<>();
        List<Field<?>> roots = topLevelFields(node.getBlock().getInputPort());
        collectActiveEntries(node, roots, "", 0, result);
        return Collections.unmodifiableList(result);
    }

    private static void collectActiveEntries(
            EditorNode node,
            List<Field<?>> fields,
            String prefix,
            int depth,
            List<PortEntry> out) {
        for (Field<?> field : fields) {
            String fullKey = prefix + field.getName();
            out.add(new PortEntry(fullKey, field, depth));

            if (field instanceof SelectField sf) {
                Object raw = node.getConstant(fullKey);
                if (raw instanceof String selected && !selected.isBlank()) {
                    List<Field<?>> nested = sf.fieldFor(selected);
                    if (!nested.isEmpty()) {
                        collectActiveEntries(node, nested, fullKey + "." + selected + ".", depth + 1, out);
                    }
                }
            }
        }
    }

    public static boolean isActivatorOutput(Field<?> field) {
        return field instanceof BooleanField;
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

    private static String stripTrailingDigits(String name) {
        int i = name.length();
        while (i > 0 && Character.isDigit(name.charAt(i - 1))) {
            i--;
        }
        return name.substring(0, i);
    }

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