-- Schema del database di Baton, versione 1.
-- Eseguito da DatabaseManager alla prima apertura di un database vuoto.
-- Le istruzioni sono separate da ';' a fine riga: non usare ';' all'interno di una istruzione.

-- Progetto: contenitore di uno o più flow chart (RF-05).
CREATE TABLE project (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    name        TEXT    NOT NULL UNIQUE COLLATE NOCASE,
    description TEXT,
    created_at  TEXT    NOT NULL,
    updated_at  TEXT    NOT NULL
);

-- Flow chart (automazione) appartenente a un progetto (RF-03).
CREATE TABLE flow_chart (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    project_id  INTEGER NOT NULL REFERENCES project (id) ON DELETE CASCADE,
    name        TEXT    NOT NULL COLLATE NOCASE,
    created_at  TEXT    NOT NULL,
    updated_at  TEXT    NOT NULL,
    UNIQUE (project_id, name)
);

-- Blocco posizionato nel flow chart. node_id è locale al flow chart.
-- block_type è il tipo registrato nella BlockFactory del core.
CREATE TABLE node (
    flow_chart_id INTEGER NOT NULL REFERENCES flow_chart (id) ON DELETE CASCADE,
    node_id       INTEGER NOT NULL CHECK (node_id >= 0),
    block_type    TEXT    NOT NULL,
    label         TEXT,
    description   TEXT,
    pos_x         REAL    NOT NULL DEFAULT 0,
    pos_y         REAL    NOT NULL DEFAULT 0,
    PRIMARY KEY (flow_chart_id, node_id)
);

-- Parametro costante inserito dall'utente (RF-06).
-- field_key usa la notazione padre.figlio delle Port (es. operation.concatenate.string2).
CREATE TABLE node_constant (
    flow_chart_id INTEGER NOT NULL,
    node_id       INTEGER NOT NULL,
    field_key     TEXT    NOT NULL,
    value_type    TEXT    NOT NULL CHECK (value_type IN ('TEXT', 'NUMBER', 'BOOLEAN')),
    value         TEXT    NOT NULL,
    PRIMARY KEY (flow_chart_id, node_id, field_key),
    FOREIGN KEY (flow_chart_id, node_id) REFERENCES node (flow_chart_id, node_id) ON DELETE CASCADE
);

-- Collegamento: un campo di uscita di un blocco alimenta un campo di ingresso di un altro.
-- Ogni campo di ingresso ha al massimo una sorgente.
CREATE TABLE link (
    flow_chart_id INTEGER NOT NULL,
    source_node   INTEGER NOT NULL,
    source_key    TEXT    NOT NULL,
    target_node   INTEGER NOT NULL,
    target_key    TEXT    NOT NULL,
    PRIMARY KEY (flow_chart_id, target_node, target_key),
    FOREIGN KEY (flow_chart_id, source_node) REFERENCES node (flow_chart_id, node_id) ON DELETE CASCADE,
    FOREIGN KEY (flow_chart_id, target_node) REFERENCES node (flow_chart_id, node_id) ON DELETE CASCADE,
    CHECK (source_node <> target_node)
);

CREATE INDEX idx_link_source ON link (flow_chart_id, source_node);

-- Attivazione: il nodo target viene eseguito solo se il nodo attivatore espone l'uscita exit_name
-- (es. ramo then/else del blocco condizione).
CREATE TABLE activation (
    flow_chart_id  INTEGER NOT NULL,
    activator_node INTEGER NOT NULL,
    exit_name      TEXT    NOT NULL,
    target_node    INTEGER NOT NULL,
    PRIMARY KEY (flow_chart_id, activator_node, target_node),
    FOREIGN KEY (flow_chart_id, activator_node) REFERENCES node (flow_chart_id, node_id) ON DELETE CASCADE,
    FOREIGN KEY (flow_chart_id, target_node) REFERENCES node (flow_chart_id, node_id) ON DELETE CASCADE,
    CHECK (activator_node <> target_node)
);

CREATE INDEX idx_activation_target ON activation (flow_chart_id, target_node);
