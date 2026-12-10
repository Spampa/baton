package it.unibg.baton.persistence.model;

final class Checks {
	private Checks() {
	}

	/** Restituisce il nome senza spazi iniziali e finali; rifiuta nomi nulli o vuoti. */
	static String name(String name, String what) {
		if (name == null || name.isBlank()) {
			throw new IllegalArgumentException(what + " must not be blank");
		}
		return name.strip();
	}

	static String key(String key, String what) {
		if (key == null || key.isBlank()) {
			throw new IllegalArgumentException(what + " must not be blank");
		}
		return key;
	}

	static int nodeId(int id, String what) {
		if (id < 0) {
			throw new IllegalArgumentException(what + " must not be negative: " + id);
		}
		return id;
	}

	/** Testo opzionale: le stringhe vuote diventano {@code null}. */
	static String optional(String text) {
		return text == null || text.isBlank() ? null : text;
	}
}
