# Design

Questo documento descrive il design di `Baton` e raccoglie tre contenuti: la modellazione UML (sezione 1), l'architettura software (sezione 2) e il design di dettaglio con i design pattern adottati (sezione 3). Si basa sui requisiti definiti nell'[SRS](03_srs.md) e sull'organizzazione del codice descritta nel documento di [Project Management](02_project_management.md) (sezione 2.2).

## 1. Modelling

I diagrammi UML sono realizzati con StarUML 5. Il file di progetto StarUML si trova in `docs/uml/baton.mdj`, mentre le immagini esportate si trovano nella cartella `docs/uml/img/`. Lo use case diagram è riportato nell'SRS (sezione 3.5); gli altri diagrammi sono collegati alle sezioni di questo documento come indicato in tabella.

| Diagramma | Contenuto | Sezione |
| :--- | :--- | :--- |
| Package diagram | Package `core`, `ui`, `persistence` e loro dipendenze | 2.2.1 |
| Component diagram | Componenti e connettori del sistema in esecuzione | 2.2.2 |
| Class diagram | Modello del dominio, da cui StarUML genera lo scheletro Java (Project Management, sezione 1.3) | 3.1 |
| State machine diagram | Stati di un'esecuzione del flow chart: validazione, esecuzione dei blocchi, attesa (blocco ritardo), completamento, errore e interruzione | 3.1 |
| Sequence diagram | Esecuzione di un flow chart dal trigger manuale fino alla notifica dell'esito alla UI, compreso il caso di blocco in errore | 3.2 |
| Activity diagram | Algoritmo del `baton-engine`: scelta del blocco successivo, valutazione del blocco condizione, gestione degli errori | 2.1 |
| Communication diagram | Salvataggio e caricamento di un progetto tra `ui`, `persistence` e database | 2.2.2 |

<!-- da completare: inserire le immagini esportate da StarUML man mano che i diagrammi vengono realizzati -->

## 2. Software Architecture

### 2.1 Stile architetturale

L'architettura di Baton combina due degli stili architetturali descritti nel libro di testo (van Vliet, sezione 11.4): uno **stile a strati** per la struttura generale dell'applicazione e uno stile **pipes and filters** per il `baton-engine`.

**Stile a strati.** I tre package del progetto corrispondono a tre livelli. Il `core` è il livello più interno e non dipende da nessun altro package; `persistence` usa il modello del `core` per salvare e caricare i progetti; `ui` usa sia `persistence` sia `core`. Si tratta di una variante a visibilità rilassata, perché la UI accede direttamente anche al `core` e non solo al livello immediatamente sottostante. Le dipendenze vanno sempre dall'esterno verso l'interno, quindi **non ci sono cicli tra i package**. In più il `core` può essere testato con JUnit senza interfaccia grafica e senza database.

**Pipes and filters.** Un flow chart di Baton è per sua natura una sequenza di elaborazioni indipendenti sui dati: ogni blocco riceve dei dati in ingresso, li elabora e produce un risultato per il blocco successivo.

| Elemento dello stile | In Baton |
| :--- | :--- |
| Componenti (filtri) | I blocchi, che elaborano i dati ricevuti sulle porte di ingresso e producono un risultato sulle porte di uscita |
| Connettori (pipe) | I collegamenti, che portano l'output di un blocco in ingresso al blocco successivo |
| Struttura di controllo | Il `baton-engine` esegue un blocco alla volta seguendo i collegamenti a partire dal trigger (RF-06) |
| Variante | Batch sequenziale: ogni blocco termina prima che parta il successivo, coerentemente con l'esclusione dell'esecuzione parallela (Won't Have). Le diramazioni sono possibili solo tramite il blocco condizione |

Il libro evidenzia due criticità di questo stile, che in Baton vengono affrontate così:

* **Formato dei dati tra filtri adiacenti:** due filtri collegati devono concordare la struttura dei dati che si scambiano. In Baton ogni porta ha un tipo di dato e un collegamento viene accettato solo se le porte sono compatibili (RF-02).
* **Gestione degli errori**, definita dal libro il "tallone d'Achille" dello stile: è difficile propagare un errore attraverso i filtri intermedi. In Baton l'errore non attraversa la catena di blocchi, ma viene intercettato direttamente dal `baton-engine`, che interrompe l'automazione e mostra quale blocco ha fallito e perché, senza far crashare l'applicazione (RF-06, RNF-02).

### 2.2 Viste architetturali

Il libro suddivide i punti di vista in tre classi (moduli, componenti e connettori, allocazione) e osserva che di solito ne basta uno per classe. Per Baton è riportata una vista per ciascuna classe.

#### 2.2.1 Vista dei moduli (decomposizione e strati)

```mermaid
flowchart TB
    UI["<b>ui</b><br/>editor grafico e gestione dei progetti"]
    PERS["<b>persistence</b><br/>database SQLite, salvataggio ed esportazione"]
    CORE["<b>core</b><br/>modello, baton-engine e blocchi"]
    UI -->|usa| PERS
    UI -->|usa| CORE
    PERS -->|usa il modello| CORE
```

| Package | Contenuto | Usa |
| :--- | :--- | :--- |
| `it.unibg.baton.core` | `core.model`: progetto, flow chart, blocco, porta e collegamento. `core.engine`: `baton-engine` e validazione dei collegamenti. `core.blocks`: blocchi concreti (RF-07, RF-08) | Solo librerie Java e Log4j |
| `it.unibg.baton.persistence` | Connessione al database SQLite, operazioni CRUD su progetti e flow chart (RF-03, RF-05), esportazione e caricamento (RF-09) | `core` |
| `it.unibg.baton.ui` | Finestre dell'applicazione, editor dei flow chart (RF-04), configurazione dei parametri dei blocchi, avvio dell'applicazione | `core`, `persistence` |

Se in futuro i package verranno separati in moduli Maven (`baton-core`, `baton-persistence`, `baton-ui`, come previsto nel Project Management), le dipendenze resteranno le stesse. Maven inoltre rifiuta le dipendenze cicliche tra moduli, quindi l'assenza di cicli verrebbe verificata già in fase di build.

<!-- da completare: package diagram StarUML (docs/uml/img/package_diagram.png) -->

#### 2.2.2 Vista componenti e connettori

La vista mostra il sistema durante l'esecuzione di un flow chart di esempio. Le frecce piene sono chiamate di procedura, quelle spesse il flusso di dati tra i blocchi e quelle tratteggiate le notifiche di eventi.

```mermaid
flowchart LR
    U(["Utente"]) --> ED["Editor (ui)"]
    ED -->|chiamata| ENG["baton-engine (core)"]
    ED -->|chiamata| PR["Persistenza (persistence)"]
    PR -->|JDBC| DB[("baton.db")]
    subgraph FC["Flow chart in esecuzione"]
        direction LR
        B1["Trigger manuale"] ==> B2["Lettura file"] ==> B3["Condizione"] ==>|vero| B4["Scrittura file"]
    end
    ENG -->|esegue| FC
    ENG -.->|eventi| ED
    ENG -.->|eventi| LOG["Log (Log4j)"]
```

I connettori, classificati secondo la Tabella 11.7 del libro, sono:

| Tipo di connettore | Tra | Uso |
| :--- | :--- | :--- |
| Chiamata di procedura | `ui` → `baton-engine`, `ui` → `persistence` → database (JDBC) | Avvio di un'esecuzione, salvataggio e caricamento dei progetti |
| Flusso di dati | Blocco → blocco, gestito dal `baton-engine` | L'output di un blocco diventa il parametro di ingresso del blocco collegato |
| Invocazione implicita | `baton-engine` → editor e log | Notifica di blocco avviato, completato o fallito, con il pattern Observer (sezione 3.2.2) |

Il `baton-engine` viene eseguito su un thread separato da quello dell'interfaccia grafica: in questo modo un blocco lento, come un ritardo o una richiesta HTTP, non blocca la finestra. Le notifiche ricevute dall'editor vengono riportate sul thread della UI prima di aggiornare la grafica.

<!-- da completare: component diagram StarUML (docs/uml/img/component_diagram.png) -->

#### 2.2.3 Vista di allocazione (incarico di lavoro e distribuzione)

**Incarico di lavoro.** Ogni package ha un responsabile, come stabilito nel Project Management (sezione 2.2):

| Area | Responsabile |
| :--- | :--- |
| `core` (`baton-engine`, modello dei blocchi, porte e collegamenti) | Nicolò Spampatti |
| `core.blocks` (blocchi concreti) | Marco Magri |
| `persistence` | Matteo Piffari |
| `ui` | Giovanni Ghilardi |

**Distribuzione.** Baton viene eseguito su un unico computer (Windows, macOS o Debian) con Java 21 installato, all'interno di una sola JVM. Il database è un file SQLite salvato nella cartella dell'utente (`~/.baton/baton.db`): il percorso viene calcolato a runtime a partire dalla proprietà `user.home`, quindi nel codice non compaiono percorsi assoluti. La connessione a internet serve solo ai blocchi che contattano servizi esterni (RF-08, RF-12).

### 2.3 Decisioni architetturali

Le decisioni principali sono riportate in forma sintetica rispetto al modello della Tabella 11.1 del libro. Le modifiche future verranno discusse tramite Issue o Pull Request, come previsto dal Project Plan (sezione 13).

| Decisione | Alternative scartate | Motivazione |
| :--- | :--- | :--- |
| Applicazione desktop all-in-one | Client-server REST con Spring Boot, web app | Baton non deve dipendere da server esterni (SRS, sezione 2.1) e deve funzionare offline |
| Tre package a strati, senza cicli | Package unico, moduli Maven separati fin dall'inizio | Separazione delle responsabilità e lavoro in parallelo con una struttura semplice; i moduli restano un'opzione |
| `baton-engine` pipes and filters sequenziale | Ogni blocco chiama direttamente il successivo | I blocchi non si conoscono tra loro e gli errori vengono gestiti in un solo punto |
| Database embedded SQLite via JDBC | File JSON, Firebase | Vincolo di progetto (database embedded), operazioni CRUD sui flow chart, nessuna installazione richiesta |
| JavaFX come libreria UI | Swing | Grafica, CSS e animazioni già disponibili per l'editor (RF-04), lo sfondo blueprint (RF-11) e il testimone (RF-13). I rischi di integrazione sono descritti nel Project Plan (sezione 6) |

### 2.4 Librerie esterne

Le dipendenze sono gestite con Maven e dichiarate nel `pom.xml`, insieme alle relative versioni.

| Libreria | Uso |
| :--- | :--- |
| `org.xerial:sqlite-jdbc` | Driver JDBC per il database embedded SQLite |
| `com.google.code.gson:gson` | Esportazione e caricamento dei progetti in formato JSON (RF-09) |
| `org.apache.logging.log4j:log4j-core` | Logging delle esecuzioni e degli errori dei blocchi, su console e su file (`baton-core`) |
| `org.openjfx:javafx-controls`, `javafx-fxml` | Interfaccia grafica ed editor a grafo (`baton-ui`) |
| `org.junit.jupiter:junit-jupiter` | Test di unità |

## 3. Software Design

### 3.1 Modello del dominio

Il modello segue il glossario dell'SRS (sezione 1.3). Un progetto contiene uno o più flow chart; ogni flow chart è composto da blocchi e collegamenti; ogni blocco ha porte di ingresso e di uscita con un tipo di dato. Un collegamento unisce sempre una porta di uscita a una porta di ingresso compatibile. I parametri non collegati a un altro blocco contengono un valore costante inserito dall'utente.

```mermaid
classDiagram
    direction LR
    class Progetto {
        -String nome
    }
    class FlowChart {
        -String nome
    }
    class Blocco {
        <<abstract>>
        -String nome
        -String descrizione
        +esegui(Map~String, Object~ input) Map~String, Object~
    }
    class Porta {
        -String nome
        -TipoDato tipo
        +isCompatibileCon(Porta altra) boolean
    }
    class Collegamento
    class TipoDato {
        <<enumeration>>
        TESTO
        NUMERO
        BOOLEANO
        FILE
    }
    Progetto "1" *-- "1..*" FlowChart
    FlowChart "1" *-- "*" Blocco
    FlowChart "1" *-- "*" Collegamento
    Blocco "1" *-- "*" Porta
    Collegamento --> "1" Porta : uscita
    Collegamento --> "1" Porta : ingresso
    Porta --> TipoDato
    Blocco <|-- TriggerManuale
    Blocco <|-- LetturaFile
    Blocco <|-- BloccoCondizione
    Blocco <|-- ScritturaFile
```

Il diagramma è una prima versione da allineare con il class diagram StarUML, dal quale verrà generato lo scheletro del codice. I blocchi concreti estendono la classe astratta `Blocco` e ridefiniscono il metodo `esegui` (`@Override`); per semplicità nel diagramma ne sono riportati solo quattro.

<!-- da completare: class diagram e state machine diagram StarUML (docs/uml/img/) -->

### 3.2 Design pattern

I pattern sono descritti con lo schema usato a lezione (Lethbridge e Laganière, capitolo 6): contesto, problema, forze e soluzione, con gli antipattern da evitare quando sono rilevanti. Nella soluzione i ruoli del pattern sono indicati tra virgolette caporali (es. «Factory») e associati alle classi di Baton. Seguendo l'indicazione del corso di non abusare dei pattern, ne sono stati applicati solo quattro, nei punti in cui emergono direttamente dai requisiti. Factory, Observer e Singleton sono descritti nel capitolo 6 di Lethbridge e Laganière; Template Method fa parte del catalogo dei pattern comportamentali di Head First Design Patterns (indicato come "Template" nell'indice dei pattern visto a lezione).

#### 3.2.1 Factory (creazione dei blocchi)

* **Contesto:** il `baton-engine` e l'editor funzionano come un framework che deve creare blocchi di cui non conosce in anticipo la classe concreta. I blocchi aumenteranno nel tempo (RF-07, RF-08, RF-12).
* **Problema:** come permettere di aggiungere un nuovo tipo di blocco a un sistema costruito sul framework, senza modificare il `core` (RNF-03)?
* **Forze:** il framework deve creare e usare classi di blocchi che non conosce ancora; la persistenza deve poter ricreare un blocco partendo solo dal tipo salvato nel database.
* **Soluzione:** il framework delega la creazione dei blocchi a una classe specializzata. Il `core` definisce l'interfaccia `BlockFactory` («Factory»), con il metodo `create(String type)` che restituisce un `Block` («GenericClass») e il metodo inverso `typeOf(Block)`. L'implementazione `BlockRegistry` («ApplSpecificFactory») associa a ogni tipo il costruttore del blocco concreto (una `Map<String, Supplier<Block>>` con riferimenti come `OperationalBlock::new`); il tipo è il nome semplice della classe. I blocchi concreti come `OperationalBlock` e `ParserBlock` sono le «ApplSpecificClass». L'editor usa la factory per popolare l'elenco dei blocchi disponibili, mentre `WorkflowAssembler` di `persistence`, quando carica un flow chart dal database, legge il tipo salvato e chiede alla factory di ricreare il blocco corretto: entrambi hanno il ruolo di «CreationRequester». Aggiungere un blocco significa quindi scrivere una nuova classe e registrarla, senza toccare il motore.

#### 3.2.2 Observer (notifiche di esecuzione)

* **Contesto:** durante un'esecuzione la UI deve sapere quale blocco è in corso (testimone, RF-13) e quale blocco è fallito e perché (RF-02, RF-06). Un'associazione diretta tra motore ed editor renderebbe le due classi inseparabili.
* **Problema:** come ridurre l'interconnessione tra il `baton-engine` e le classi che devono essere avvisate, che appartengono a moduli diversi (`core` e `ui`)?
* **Forze:** si vuole la massima flessibilità: il motore deve restare utilizzabile e testabile senza interfaccia, e deve poter notificare più destinatari (editor e logger). Se il `baton-engine` chiamasse direttamente l'editor, il `core` dipenderebbe dalla `ui`, creando un ciclo tra i package.
* **Soluzione:** il `core` definisce l'interfaccia `EsecuzioneListener` («Observer»), con i metodi `bloccoAvviato`, `bloccoCompletato`, `bloccoFallito` ed `esecuzioneTerminata`, che specializzano il metodo generico `update()`. Il `baton-engine` svolge insieme i ruoli di «Observable» e «ConcreteObservable»: mantiene una lista di listener (`addObserver()`) e li notifica a ogni passo (`notifyObservers()`). Editor e logger («ConcreteObserver») implementano l'interfaccia e si registrano come listener. Si usa un'interfaccia propria perché `java.util.Observable` è deprecata da Java 9.
* **Antipattern evitati:** collegare direttamente osservatore e osservabile in modo che abbiano un riferimento l'uno all'altro; rendere gli osservatori sottoclassi dell'osservabile.

#### 3.2.3 Singleton (connessione al database)

* **Contesto:** tutte le classi di `persistence` che leggono e scrivono progetti e flow chart devono accedere allo stesso file `baton.db`, quindi deve esistere una sola istanza della classe che gestisce la connessione.
* **Problema:** come garantire che non sia mai possibile creare più di un'istanza di questa classe?
* **Forze:** un costruttore pubblico non può garantire che venga creata una sola istanza; l'istanza deve però essere accessibile a tutte le classi che ne hanno bisogno.
* **Soluzione:** la classe `DatabaseManager` («Singleton») ha un costruttore privato, un attributo statico `instance` (theInstance) e un metodo statico `getInstance()` che crea l'istanza al primo accesso e restituisce sempre la stessa. Al primo accesso apre la connessione e crea le tabelle se non esistono. Siccome il Singleton rende più difficili i test, il percorso del database può essere impostato prima del primo utilizzo con `setDatabasePath(Path)` e la connessione può essere chiusa con `shutdown()`: i test JUnit usano un database temporaneo, senza toccare quello dell'utente. L'accesso alla connessione è serializzato dai metodi `inTransaction` e `query`, perché la UI e il `baton-engine` lavorano su thread diversi.

#### 3.2.4 Template Method (esecuzione di un blocco)

* **Contesto:** ogni blocco concreto (RF-07, RF-08) ha una logica diversa, ma tutti devono rispettare la stessa sequenza: validare gli input ricevuti, eseguire l'operazione e validare gli output prodotti.
* **Problema:** come garantire che la validazione avvenga sempre, senza ripeterla in ogni blocco e senza che un blocco possa saltarla?
* **Forze:** separare ciò che cambia (la logica del singolo blocco) da ciò che non cambia (la sequenza di validazione); il `baton-engine` deve invocare tutti i blocchi allo stesso modo, senza conoscerne la classe concreta.
* **Soluzione:** la classe astratta `Block` definisce il metodo `final` `run(Map<String, Object>)` (il metodo template), che contiene lo scheletro dell'algoritmo: valida i valori con la porta di input (`inputPort.validate`), chiama il metodo astratto `exec(Input)` e valida il risultato con la porta di output (`outputPort.validate`); se `exec` restituisce `null` viene sollevata una `IllegalStateException`. I blocchi concreti (`OperationalBlock`, `ParserBlock`, `StringManipulationBlock`, `FileWriterBlock`, `TriggerBlock`) ridefiniscono solo `exec` con `@Override`. Siccome `run` è `final`, nessuna sottoclasse può modificare la sequenza o saltare la validazione.

### 3.3 Base di dati

Il database è un file SQLite (`~/.baton/baton.db`, sezione 2.2.3) a cui si accede via JDBC con il driver `org.xerial:sqlite-jdbc`. Lo schema si trova in `baton-persistence/src/main/resources/db/schema.sql` e viene creato da `DatabaseManager` alla prima apertura.

```mermaid
erDiagram
    project ||--o{ flow_chart : contiene
    flow_chart ||--o{ node : contiene
    node ||--o{ node_constant : "ha parametri"
    node ||--o{ link : "sorgente di"
    node ||--o{ link : "destinazione di"
    node ||--o{ activation : "attiva"
    node ||--o{ activation : "attivato da"

    project {
        INTEGER id PK
        TEXT name UK "univoco, senza distinzione maiuscole/minuscole"
        TEXT description "opzionale"
        TEXT created_at "ISO-8601"
        TEXT updated_at "ISO-8601"
    }
    flow_chart {
        INTEGER id PK
        INTEGER project_id FK
        TEXT name "univoco nel progetto"
        TEXT created_at
        TEXT updated_at
    }
    node {
        INTEGER flow_chart_id PK, FK
        INTEGER node_id PK "locale al flow chart"
        TEXT block_type "tipo della BlockFactory"
        TEXT label "nome scelto dall'utente"
        TEXT description
        REAL pos_x
        REAL pos_y
    }
    node_constant {
        INTEGER flow_chart_id PK, FK
        INTEGER node_id PK, FK
        TEXT field_key PK "notazione padre.figlio"
        TEXT value_type "TEXT, NUMBER, BOOLEAN"
        TEXT value
    }
    link {
        INTEGER flow_chart_id PK, FK
        INTEGER source_node FK
        TEXT source_key
        INTEGER target_node PK, FK
        TEXT target_key PK
    }
    activation {
        INTEGER flow_chart_id PK, FK
        INTEGER activator_node PK, FK
        TEXT exit_name
        INTEGER target_node PK, FK
    }
```

| Tabella | Contenuto |
| :--- | :--- |
| `project` | Progetti dell'utente (RF-05) |
| `flow_chart` | Flow chart di un progetto (RF-03) |
| `node` | Blocchi del flow chart con tipo, dati descrittivi modificati dall'utente (RF-01) e posizione nell'editor (RF-04) |
| `node_constant` | Parametri costanti inseriti dall'utente (RF-06) |
| `link` | Collegamenti tra un campo di uscita e un campo di ingresso; la chiave primaria garantisce che ogni ingresso abbia al massimo una sorgente |
| `activation` | Esecuzione condizionata di un nodo in base all'uscita di un altro: avvio dal trigger manuale e rami del blocco condizione (RF-07) |

Scelte principali:

* **Integrità referenziale.** Le chiavi esterne sono attivate su ogni connessione (`PRAGMA foreign_keys = ON`) e usano `ON DELETE CASCADE`: eliminando un progetto vengono eliminati i suoi flow chart e, a cascata, blocchi, parametri, collegamenti e attivazioni.
* **Identificativi dei nodi locali al flow chart.** Il `Workflow` del core assegna gli identificativi con un contatore, quindi al caricamento possono cambiare: `WorkflowAssembler` ricrea i blocchi tramite la `BlockFactory` e mantiene la corrispondenza tra identificativi salvati e identificativi del motore (`AssembledWorkflow`).
* **Parametri tipizzati.** I valori costanti sono salvati come testo insieme al tipo (`TEXT`, `NUMBER`, `BOOLEAN`); i numeri usano la rappresentazione di `BigDecimal`, il tipo dei `NumericField`, così non si perde precisione.
* **Salvataggio atomico.** Un flow chart viene sempre salvato per intero in una sola transazione: se qualcosa fallisce il contenuto precedente resta invariato.
* **Versione dello schema.** La versione è salvata in `PRAGMA user_version`; un database creato da una versione più recente dell'applicazione viene rifiutato invece di essere danneggiato.

Le classi del package `it.unibg.baton.persistence` sono:

| Classe | Responsabilità |
| :--- | :--- |
| `DatabaseManager` | Connessione, creazione dello schema e transazioni (Singleton, sezione 3.2.3) |
| `model.Project`, `model.FlowChart`, `model.NodeData`, `model.Link`, `model.Activation` | Record immutabili che rappresentano i dati salvati e ne verificano la coerenza |
| `ProjectRepository`, `FlowChartRepository` | Operazioni CRUD su progetti e flow chart (RF-03, RF-05) |
| `WorkflowAssembler`, `AssembledWorkflow` | Trasformazione di un flow chart salvato nel `Workflow` eseguibile dal `baton-engine` |
| `ProjectExchange` | Esportazione e caricamento di un progetto in un file JSON con Gson (RF-09) |
| `PersistenceException`, `DuplicateNameException` | Errori del database, intercettati dalla UI per mostrare un alert (RNF-02) |

### 3.4 Metriche e complessità

Quando il codice sarà disponibile verranno riportate alcune misurazioni con gli strumenti visti a lezione (ad esempio JDepend per l'accoppiamento e l'assenza di cicli tra package, SonarLint o PMD per la qualità del codice) e il calcolo della complessità ciclomatica di McCabe su un metodo del `baton-engine`.

<!-- da completare -->
