package it.unibg.baton.core.block;

import java.util.List;
import java.util.Map;

import it.unibg.baton.core.field.BooleanField;

public class TriggerBlock extends Block {
	private static final BooleanField startField = new BooleanField("start", "Exit used to activate the first nodes", true);

    public TriggerBlock() {
		super("TriggerBlock",
				"Manually starts execution when activated.",
				List.of(),
				List.of(startField));
    }

    @Override
    protected Map<String, Object> exec(Input in) {
    	return Map.of("start", true);
    }
}
