package it.unibg.baton.ui.view;

import java.io.File;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;

import it.unibg.baton.persistence.model.FlowChart;
import it.unibg.baton.persistence.model.Project;
import it.unibg.baton.ui.controller.PersistenceController;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

/**
 * Schermata iniziale: elenco dei progetti e, dentro ogni progetto, elenco dei suoi flow.
 * È l'unico punto da cui si crea o si apre un flow, che quindi appartiene sempre a un progetto.
 */
public class HomeView extends BorderPane {

    private static final double CARD_WIDTH = 300;
    private static final double PREVIEW_HEIGHT = 112;
    private static final double FOLDER_HEIGHT = 140;
    private static final double FOLDER_FRONT_HEIGHT = 112;
    private static final double GAP = 18;
    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ITALIAN).withZone(ZoneId.systemDefault());

    private final PersistenceController persistence;
    private final Consumer<FlowChart> onOpenFlow;
    private final VBox page = new VBox(20);

    public HomeView(PersistenceController persistence, Consumer<FlowChart> onOpenFlow) {
        this.persistence = persistence;
        this.onOpenFlow = onOpenFlow;
        getStyleClass().add("home-view");

        Label brand = new Label("Baton");
        brand.getStyleClass().add("brand-title");
        HBox topBar = new HBox(brand);
        topBar.setAlignment(Pos.CENTER_LEFT);
        topBar.getStyleClass().add("top-toolbar");
        setTop(topBar);

        page.setPadding(new Insets(36, 40, 40, 40));
        page.setMaxWidth(3 * CARD_WIDTH + 2 * GAP + 80 + 12);
        StackPane centered = new StackPane(page);
        centered.setAlignment(Pos.TOP_CENTER);

        ScrollPane scroll = new ScrollPane(centered);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("home-scroll");
        setCenter(scroll);

        showProjects();
    }

    // --- Pagina dei progetti ---

    public void showProjects() {
        guarded("Impossibile leggere i progetti", () -> {
            List<Project> projects = persistence.listProjects();

            Button importBtn = button("Importa", "secondary-btn", this::importProject);
            Button newBtn = button("Nuovo progetto", "run-btn", this::createProject);

            FlowPane cards = cardGrid();
            for (Project project : projects) {
                cards.getChildren().add(projectCard(project));
            }

            page.getChildren().setAll(
                    pageHeader("Progetti", null, importBtn, newBtn),
                    projects.isEmpty()
                            ? emptyState("Nessun progetto", "Crea un progetto per iniziare a costruire i tuoi flow.")
                            : cards);
        });
    }

    private Node projectCard(Project project) {
        int flows = persistence.listFlowCharts(project.id()).size();

        // Cartella: la linguetta è lo sfondo del pulsante, davanti c'è il pannello con i testi
        VBox front = cardText(project.name(), project.description(),
                flows + " flow, " + modified(project.updatedAt()));
        front.getStyleClass().add("folder-front");
        front.setAlignment(Pos.BOTTOM_LEFT);
        front.setMinHeight(FOLDER_FRONT_HEIGHT);
        front.setMaxHeight(FOLDER_FRONT_HEIGHT);
        StackPane folder = new StackPane(front);
        folder.setAlignment(Pos.BOTTOM_LEFT);
        folder.setMinHeight(FOLDER_HEIGHT);
        folder.setMaxHeight(FOLDER_HEIGHT);

        return card(folder, "folder-card", project.name(), FOLDER_HEIGHT - FOLDER_FRONT_HEIGHT + 8,
                () -> showProject(project),
                menuItem("Modifica", () -> editProject(project, this::showProjects)),
                menuItem("Esporta", () -> exportProject(project)),
                menuItem("Elimina", () -> deleteProject(project)));
    }

    // --- Pagina di un progetto ---

    public void showProject(Project project) {
        guarded("Impossibile leggere i flow del progetto", () -> {
            List<FlowChart> flows = persistence.listFlowCharts(project.id());

            Button back = button("‹ Progetti", "back-btn", this::showProjects);
            Button editBtn = button("Modifica", "secondary-btn",
                    () -> editProject(project, () -> showProjectById(project.id())));
            Button exportBtn = button("Esporta", "secondary-btn", () -> exportProject(project));
            Button newBtn = button("Nuovo flow", "run-btn", () -> createFlow(project));

            FlowPane cards = cardGrid();
            for (FlowChart flow : flows) {
                cards.getChildren().add(flowCard(project, flow));
            }

            page.getChildren().setAll(
                    new VBox(6, back, pageHeader(project.name(), project.description(), editBtn, exportBtn, newBtn)),
                    flows.isEmpty()
                            ? emptyState("Nessun flow", "Crea il primo flow di questo progetto.")
                            : cards);
        });
    }

    private void showProjectById(long projectId) {
        persistence.listProjects().stream()
                .filter(p -> p.id() == projectId)
                .findFirst()
                .ifPresentOrElse(this::showProject, this::showProjects);
    }

    private Node flowCard(Project project, FlowChart flow) {
        int blocks = flow.nodes().size();
        VBox text = cardText(flow.name(), null,
                blocks + (blocks == 1 ? " blocco, " : " blocchi, ") + modified(flow.updatedAt()));
        // Il menu sta accanto al nome, fuori dalla miniatura: a destra serve spazio per non coprire il testo
        text.setPadding(new Insets(12, 52, 14, 14));
        VBox content = new VBox(new FlowPreview(flow, CARD_WIDTH, PREVIEW_HEIGHT), text);

        return card(content, "home-card", flow.name(), PREVIEW_HEIGHT + 12,
                () -> onOpenFlow.accept(flow),
                menuItem("Rinomina", () -> renameFlow(project, flow)),
                menuItem("Elimina", () -> deleteFlow(project, flow)));
    }

    // --- Azioni sui progetti ---

    private void createProject() {
        promptProject("Nuovo progetto", "Crea", "", "").ifPresent(input ->
                guarded("Impossibile creare il progetto", () ->
                        showProject(persistence.createProject(input.name(), input.description()))));
    }

    private void editProject(Project project, Runnable onDone) {
        String description = project.description() != null ? project.description() : "";
        promptProject("Modifica progetto", "Salva", project.name(), description).ifPresent(input ->
                guarded("Impossibile modificare il progetto", () -> {
                    persistence.updateProject(project, input.name(), input.description());
                    onDone.run();
                }));
    }

    private void deleteProject(Project project) {
        if (confirmDelete("Eliminare il progetto \"" + project.name() + "\"?",
                "Verranno eliminati anche tutti i suoi flow. L'operazione non si può annullare.")) {
            guarded("Impossibile eliminare il progetto", () -> {
                persistence.deleteProject(project.id());
                showProjects();
            });
        }
    }

    private void exportProject(Project project) {
        FileChooser chooser = projectFileChooser("Esporta progetto");
        chooser.setInitialFileName(project.name().replaceAll("[^a-zA-Z0-9._-]", "_") + ".json");
        File file = chooser.showSaveDialog(getScene().getWindow());
        if (file != null) {
            guarded("Impossibile esportare il progetto", () -> {
                persistence.exportProject(project.id(), file.toPath());
                showAlert(Alert.AlertType.INFORMATION, "Progetto esportato", file.getAbsolutePath());
            });
        }
    }

    private void importProject() {
        File file = projectFileChooser("Importa progetto").showOpenDialog(getScene().getWindow());
        if (file != null) {
            guarded("Impossibile importare il progetto", () ->
                    showProject(persistence.importProject(file.toPath())));
        }
    }

    // --- Azioni sui flow ---

    private void createFlow(Project project) {
        promptName("Nuovo flow", "").ifPresent(name ->
                guarded("Impossibile creare il flow", () ->
                        onOpenFlow.accept(persistence.createEmptyFlowChart(project.id(), name))));
    }

    private void renameFlow(Project project, FlowChart flow) {
        promptName("Rinomina flow", flow.name()).ifPresent(name ->
                guarded("Impossibile rinominare il flow", () -> {
                    persistence.renameFlowChart(flow, name);
                    showProject(project);
                }));
    }

    private void deleteFlow(Project project, FlowChart flow) {
        if (confirmDelete("Eliminare il flow \"" + flow.name() + "\"?",
                "L'operazione non si può annullare.")) {
            guarded("Impossibile eliminare il flow", () -> {
                persistence.deleteFlowChart(flow.id());
                showProject(project);
            });
        }
    }

    // --- Componenti ---

    private HBox pageHeader(String title, String description, Button... actions) {
        Label titleLabel = new Label(title);
        titleLabel.getStyleClass().add("page-title");
        VBox text = new VBox(4, titleLabel);
        if (description != null) {
            Label descriptionLabel = new Label(description);
            descriptionLabel.getStyleClass().add("page-description");
            descriptionLabel.setWrapText(true);
            text.getChildren().add(descriptionLabel);
        }
        HBox.setHgrow(text, Priority.ALWAYS);

        HBox buttons = new HBox(8, actions);
        buttons.setAlignment(Pos.TOP_RIGHT);
        buttons.setMinWidth(USE_PREF_SIZE);
        return new HBox(20, text, buttons);
    }

    private FlowPane cardGrid() {
        return new FlowPane(GAP, GAP);
    }

    private VBox cardText(String name, String description, String details) {
        Label nameLabel = new Label(name);
        nameLabel.getStyleClass().add("card-title");
        VBox text = new VBox(3, nameLabel);
        if (description != null) {
            Label descriptionLabel = new Label(description.lines().findFirst().orElse(""));
            descriptionLabel.getStyleClass().add("card-description");
            text.getChildren().add(descriptionLabel);
        }
        Label detailsLabel = new Label(details);
        detailsLabel.getStyleClass().add("muted-label");
        text.getChildren().add(detailsLabel);
        text.setPadding(new Insets(12, 14, 14, 14));
        return text;
    }

    private Node card(Region content, String styleClass, String name, double menuTop,
            Runnable onOpen, MenuItem... actions) {
        content.setPrefWidth(CARD_WIDTH);
        content.setMaxWidth(CARD_WIDTH);

        Button open = new Button();
        open.setGraphic(content);
        open.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        open.setAccessibleText("Apri " + name);
        open.getStyleClass().add(styleClass);
        open.setMaxHeight(Double.MAX_VALUE);
        open.setOnAction(e -> onOpen.run());

        MenuButton menu = new MenuButton("•••", null, actions);
        menu.setAccessibleText("Azioni per " + name);
        menu.getStyleClass().add("card-menu");
        StackPane.setAlignment(menu, Pos.TOP_RIGHT);
        StackPane.setMargin(menu, new Insets(menuTop, 8, 8, 8));

        return new StackPane(open, menu);
    }

    private Node emptyState(String title, String hint) {
        Label titleLabel = new Label(title);
        titleLabel.getStyleClass().add("card-title");
        Label hintLabel = new Label(hint);
        hintLabel.getStyleClass().add("page-description");
        VBox box = new VBox(6, titleLabel, hintLabel);
        box.setAlignment(Pos.CENTER);
        box.getStyleClass().add("empty-state");
        return box;
    }

    private static Button button(String text, String styleClass, Runnable action) {
        Button button = new Button(text);
        button.getStyleClass().add(styleClass);
        button.setOnAction(e -> action.run());
        return button;
    }

    private static MenuItem menuItem(String text, Runnable action) {
        MenuItem item = new MenuItem(text);
        item.setOnAction(e -> action.run());
        return item;
    }

    private static String modified(Instant when) {
        return "modificato il " + DATE.format(when);
    }

    // --- Finestre di dialogo ---

    private record ProjectInput(String name, String description) {}

    private Optional<ProjectInput> promptProject(String title, String confirmText, String name, String description) {
        TextField nameField = new TextField(name);
        nameField.setPrefColumnCount(26);
        TextArea descriptionArea = new TextArea(description);
        descriptionArea.setPromptText("Facoltativa");
        descriptionArea.setPrefRowCount(3);
        descriptionArea.setPrefColumnCount(26);
        descriptionArea.setWrapText(true);

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(10);
        grid.setPadding(new Insets(14));
        grid.addRow(0, new Label("Nome"), nameField);
        grid.addRow(1, new Label("Descrizione"), descriptionArea);

        ButtonType confirm = new ButtonType(confirmText, ButtonBar.ButtonData.OK_DONE);
        Dialog<ProjectInput> dialog = new Dialog<>();
        dialog.setTitle(title);
        dialog.getDialogPane().getButtonTypes().addAll(confirm, ButtonType.CANCEL);
        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().lookupButton(confirm).disableProperty().bind(
                nameField.textProperty().map(String::isBlank));
        dialog.setResultConverter(button -> button == confirm
                ? new ProjectInput(nameField.getText(), descriptionArea.getText())
                : null);
        dialog.setOnShown(e -> nameField.requestFocus());
        prepare(dialog);
        return dialog.showAndWait();
    }

    private Optional<String> promptName(String title, String initialName) {
        TextInputDialog dialog = new TextInputDialog(initialName);
        dialog.setTitle(title);
        dialog.setHeaderText(null);
        dialog.setGraphic(null);
        dialog.setContentText("Nome");
        dialog.getDialogPane().lookupButton(ButtonType.OK).disableProperty().bind(
                dialog.getEditor().textProperty().map(String::isBlank));
        prepare(dialog);
        return dialog.showAndWait();
    }

    private boolean confirmDelete(String question, String consequence) {
        ButtonType delete = new ButtonType("Elimina", ButtonBar.ButtonData.OK_DONE);
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, consequence, delete, ButtonType.CANCEL);
        alert.setTitle("Conferma eliminazione");
        alert.setHeaderText(question);
        prepare(alert);
        alert.getDialogPane().getStyleClass().add("danger-dialog");
        return alert.showAndWait().filter(delete::equals).isPresent();
    }

    private void showAlert(Alert.AlertType type, String header, String message) {
        Alert alert = new Alert(type, message);
        alert.setTitle("Baton");
        alert.setHeaderText(header);
        prepare(alert);
        alert.showAndWait();
    }

    private void prepare(Dialog<?> dialog) {
        if (getScene() != null) {
            dialog.initOwner(getScene().getWindow());
        }
        DialogTheme.apply(dialog);
    }

    private static FileChooser projectFileChooser(String title) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(title);
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Progetto Baton (*.json)", "*.json"));
        return chooser;
    }

    private void guarded(String errorHeader, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException ex) {
            showAlert(Alert.AlertType.ERROR, errorHeader, ex.getMessage());
        }
    }
}
