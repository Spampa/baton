package it.unibg.baton.core.block;

import java.util.List;
import java.util.Map;

public class TriggerBlock extends Block {
    public TriggerBlock() {
		super("TriggerBlock",
				"Manually starts execution when activated.",
				List.of(),
				List.of());
    }

    @Override
    protected Map<String, Object> exec(Input in) {
		//TODO Manca un modo per configurare lo script e un runtime per eseguirlo
    	
    	return Map.of();
    }
}
