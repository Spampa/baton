package it.unibg.baton.persistence.model;

import java.time.Instant;

/**
 * Progetto salvato: contenitore di uno o più flow chart (RF-05).
 *
 * @param id          identificativo assegnato dal database
 * @param name        nome univoco (maiuscole e minuscole non contano)
 * @param description descrizione opzionale, {@code null} se assente
 * @param createdAt   istante di creazione
 * @param updatedAt   istante dell'ultima modifica del progetto o di un suo flow chart
 */
public record Project(long id, String name, String description, Instant createdAt, Instant updatedAt) {

	public Project {
		name = Checks.name(name, "Project name");
		description = Checks.optional(description);
	}

	public Project withName(String name) {
		return new Project(id, name, description, createdAt, updatedAt);
	}

	public Project withDescription(String description) {
		return new Project(id, name, description, createdAt, updatedAt);
	}
}
