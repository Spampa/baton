package it.unibg.baton.ui.model;

import java.util.List;
import java.util.Map;

import it.unibg.baton.core.block.Port;
import it.unibg.baton.core.field.BooleanField;
import it.unibg.baton.core.field.Field;
import it.unibg.baton.core.field.NumericField;
import it.unibg.baton.core.field.SelectField;
import it.unibg.baton.core.field.TextField;

public final class PortHelper {

    private PortHelper() {}

    public static List<Field<?>> topLevelFields(Port port) {
        return port.getIndex().entrySet().stream()
                .filter(e -> !e.getKey().contains("."))
                .<Field<?>>map(Map.Entry::getValue)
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
}