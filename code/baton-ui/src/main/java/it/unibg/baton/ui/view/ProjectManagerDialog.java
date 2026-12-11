package it.unibg.baton.ui.view;

import java.io.File;
import java.net.URL;
import java.util.List;
import java.util.Optional;

import it.unibg.baton.persistence.PersistenceException;
import it.unibg.baton.persistence.model.FlowChart;
import it.unibg.baton.persistence.model.Project;
import it.unibg.baton.ui.controller.PersistenceController;
import javafx.geometry.Insets;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Window;

public class ProjectManagerDialog extends Dialog<FlowChart> {

    private final PersistenceController persistence;
    private final ListView<Project> projectList = new ListView<>();
    private final ListView<FlowChart> chartList = new ListView<>();

    private Button openChartBtn;

    public ProjectManagerDialog(PersistenceController persistence, Window owner) {
        this.persistence = persistence;
        initOwner(owner);
        setTitle("Gestione Progetti e Flow Chart");
        setResizable(true);

        URL css = getClass().getResource("/styles/baton.css");
        if (css != null) {
            getDialogPane().getStylesheets().add(css.toExternalForm());
        }
        getDialogPane().getStyleClass().add("manager-dialog");

        ButtonType openType = new ButtonType("Apri Flow Chart", ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(openType, ButtonType.CLOSE);

        openChartBtn = (Button) getDialogPane().lookupButton(openType);
        openChartBtn.getStyleClass().add("run-btn");
        openChartBtn.setDisable(true);

        HBox root = new HBox(16, buildProjectsColumn(), buildChartsColumn());
        root.setPadding(new Insets(12));
        root.setPrefSize(760, 440);
        getDialogPane().setContent(root);

        configureCells();
        bindSelection();
        reloadProjects(persistence.getCurrentProject());

        setResultConverter(btn -> btn == openType ? chartList.getSelectionModel().getSelectedItem() : null);
    }

    private VBox buildProjectsColumn() {
        Label title = new Label("PROGETTI");
        title.getStyleClass().add("section-title");

        Button newBtn = styledBtn("+ Nuovo", "secondary-btn");
        newBtn.setOnAction(e -> onNewProject());

        Button editBtn = styledBtn("Modifica", "secondary-btn");
        editBtn.setOnAction(e -> onEditProject());

        Button deleteBtn = styledBtn("Elimina", "small-danger-btn");
        deleteBtn.setOnAction(e -> onDeleteProject());

        Button exportBtn = styledBtn("Esporta JSON", "secondary-btn");
        exportBtn.setOnAction(e -> onExportProject());

        Button importBtn = styledBtn("Importa JSON", "secondary-btn");
        importBtn.setOnAction(e -> onImportProject());

        HBox row1 = new HBox(6, newBtn, editBtn, deleteBtn);
        HBox row2 = new HBox(6, exportBtn, importBtn);

        VBox.setVgrow(projectList, Priority.ALWAYS);
        VBox col = new VBox(8, title, projectList, row1, row2);
        HBox.setHgrow(col, Priority.ALWAYS);
        return col;
    }

    private VBox buildChartsColumn() {
        Label title = new Label("FLOW CHART DEL PROGETTO");
        title.getStyleClass().add("section-title");

        Button newBtn = styledBtn("+ Nuovo Flow Chart", "secondary-btn");
        newBtn.setOnAction(e -> onNewChart());

        Button renameBtn = styledBtn("Rinomina", "secondary-btn");
        renameBtn.setOnAction(e -> onRenameChart());

        Button deleteBtn = styledBtn("Elimina", "small-danger-btn");
        deleteBtn.setOnAction(e -> onDeleteChart());

        HBox actions = new HBox(6, newBtn, renameBtn, deleteBtn);

        VBox.setVgrow(chartList, Priority.ALWAYS);
        VBox col = new VBox(8, title, chartList, actions);
        HBox.setHgrow(col, Priority.ALWAYS);
        return col;
    }

    private Button styledBtn(String text, String styleClass) {
        Button b = new Button(text);
        b.getStyleClass().add(styleClass);
        return b;
    }

    private void configureCells() {
        projectList.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(Project item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                } else {
                    String desc = item.description() != null ? " — " + item.description() : "";
                    setText(item.name() + desc);
                }
            }
        });

        chartList.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(FlowChart item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                } else {
                    setText(item.name() + "  (" + item.nodes().size() + " blocchi)");
                }
            }
        });

        // Doppio click apre subito il flow chart
        chartList.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2 && chartList.getSelectionModel().getSelectedItem() != null) {
                setResult(chartList.getSelectionModel().getSelectedItem());
                close();
            }
        });
    }

    private void bindSelection() {
        projectList.getSelectionModel().selectedItemProperty().addListener((obs, oldP, newP) -> {
            reloadCharts(newP, null);
        });

        chartList.getSelectionModel().selectedItemProperty().addListener((obs, oldC, newC) -> {
            openChartBtn.setDisable(newC == null);
        });
    }

    private void reloadProjects(Project selectTarget) {
        try {
            List<Project> all = persistence.listProjects();
            projectList.getItems().setAll(all);
            if (selectTarget != null) {
                all.stream()
                        .filter(p -> p.id() == selectTarget.id())
                        .findFirst()
                        .ifPresent(p -> projectList.getSelectionModel().select(p));
            } else if (!all.isEmpty()) {
                projectList.getSelectionModel().selectFirst();
            } else {
                chartList.getItems().clear();
            }
        } catch (PersistenceException ex) {
            showError("Errore database", ex.getMessage());
        }
    }

    private void reloadCharts(Project project, FlowChart selectTarget) {
        chartList.getItems().clear();
        openChartBtn.setDisable(true);
        if (project == null) {
            return;
        }
        try {
            List<FlowChart> charts = persistence.listFlowCharts(project.id());
            chartList.getItems().setAll(charts);
            if (selectTarget != null) {
                charts.stream()
                        .filter(c -> c.id() == selectTarget.id())
                        .findFirst()
                        .ifPresent(c -> chartList.getSelectionModel().select(c));
            }
        } catch (PersistenceException ex) {
            showError("Errore database", ex.getMessage());
        }
    }

    private void onNewProject() {
        promptProjectDetails("Nuovo Progetto", "", "").ifPresent(input -> {
            try {
                Project created = persistence.createProject(input.name(), input.description());
                reloadProjects(created);
            } catch (RuntimeException ex) {
                showError("Impossibile creare il progetto", ex.getMessage());
            }
        });
    }

    private void onEditProject() {
        Project selected = projectList.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        promptProjectDetails("Modifica Progetto", selected.name(),
                selected.description() != null ? selected.description() : "").ifPresent(input -> {
            try {
                Project updated = persistence.updateProject(selected, input.name(), input.description());
                reloadProjects(updated);
            } catch (RuntimeException ex) {
                showError("Impossibile aggiornare il progetto", ex.getMessage());
            }
        });
    }

    private void onDeleteProject() {
        Project selected = projectList.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "Eliminare il progetto '" + selected.name() + "' e tutti i suoi flow chart?",
                ButtonType.YES, ButtonType.NO);
        confirm.setHeaderText("Conferma eliminazione");
        if (confirm.showAndWait().orElse(ButtonType.NO) == ButtonType.YES) {
            try {
                persistence.deleteProject(selected.id());
                reloadProjects(null);
            } catch (PersistenceException ex) {
                showError("Errore eliminazione", ex.getMessage());
            }
        }
    }

    private void onExportProject() {
        Project selected = projectList.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showError("Esportazione", "Seleziona prima un progetto da esportare.");
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Esporta progetto Baton");
        chooser.setInitialFileName(selected.name().replaceAll("[^a-zA-Z0-9._-]", "_") + ".json");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Progetto Baton (*.json)", "*.json"));
        File file = chooser.showSaveDialog(getDialogPane().getScene().getWindow());
        if (file != null) {
            try {
                persistence.exportProject(selected.id(), file.toPath());
                Alert ok = new Alert(Alert.AlertType.INFORMATION, "Progetto esportato in:\n" + file.getAbsolutePath());
                ok.setHeaderText("Esportazione completata");
                ok.showAndWait();
            } catch (PersistenceException ex) {
                showError("Errore esportazione", ex.getMessage());
            }
        }
    }

    private void onImportProject() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Importa progetto Baton");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Progetto Baton (*.json)", "*.json"));
        File file = chooser.showOpenDialog(getDialogPane().getScene().getWindow());
        if (file != null) {
            try {
                Project imported = persistence.importProject(file.toPath());
                reloadProjects(imported);
            } catch (PersistenceException ex) {
                showError("Errore importazione", ex.getMessage());
            }
        }
    }

    private void onNewChart() {
        Project selectedProject = projectList.getSelectionModel().getSelectedItem();
        if (selectedProject == null) {
            showError("Nuovo Flow Chart", "Crea o seleziona prima un progetto.");
            return;
        }
        TextInputDialog dialog = new TextInputDialog();
        dialog.setTitle("Nuovo Flow Chart");
        dialog.setHeaderText("Nuovo flow chart in '" + selectedProject.name() + "'");
        dialog.setContentText("Nome:");
        dialog.showAndWait().ifPresent(name -> {
            try {
                FlowChart created = persistence.createEmptyFlowChart(selectedProject.id(), name);
                reloadCharts(selectedProject, created);
            } catch (RuntimeException ex) {
                showError("Impossibile creare il flow chart", ex.getMessage());
            }
        });
    }

    private void onRenameChart() {
        Project selectedProject = projectList.getSelectionModel().getSelectedItem();
        FlowChart selectedChart = chartList.getSelectionModel().getSelectedItem();
        if (selectedProject == null || selectedChart == null) {
            return;
        }
        TextInputDialog dialog = new TextInputDialog(selectedChart.name());
        dialog.setTitle("Rinomina Flow Chart");
        dialog.setHeaderText("Nuovo nome per '" + selectedChart.name() + "'");
        dialog.setContentText("Nome:");
        dialog.showAndWait().ifPresent(newName -> {
            try {
                FlowChart saved = persistence.renameFlowChart(selectedChart, newName);
                reloadCharts(selectedProject, saved);
            } catch (RuntimeException ex) {
                showError("Impossibile rinominare il flow chart", ex.getMessage());
            }
        });
    }

    private void onDeleteChart() {
        Project selectedProject = projectList.getSelectionModel().getSelectedItem();
        FlowChart selectedChart = chartList.getSelectionModel().getSelectedItem();
        if (selectedProject == null || selectedChart == null) {
            return;
        }
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "Eliminare il flow chart '" + selectedChart.name() + "'?",
                ButtonType.YES, ButtonType.NO);
        confirm.setHeaderText("Conferma eliminazione");
        if (confirm.showAndWait().orElse(ButtonType.NO) == ButtonType.YES) {
            try {
                persistence.deleteFlowChart(selectedChart.id());
                reloadCharts(selectedProject, null);
            } catch (PersistenceException ex) {
                showError("Errore eliminazione", ex.getMessage());
            }
        }
    }

    private record ProjectInput(String name, String description) {}

    private Optional<ProjectInput> promptProjectDetails(String title, String initName, String initDesc) {
        Dialog<ProjectInput> dlg = new Dialog<>();
        dlg.setTitle(title);
        dlg.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        TextField nameField = new TextField(initName);
        nameField.setPromptText("Nome progetto");
        TextArea descArea = new TextArea(initDesc);
        descArea.setPromptText("Descrizione opzionale...");
        descArea.setPrefRowCount(3);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);
        grid.setPadding(new Insets(10));
        grid.add(new Label("Nome:"), 0, 0);
        grid.add(nameField, 1, 0);
        grid.add(new Label("Descrizione:"), 0, 1);
        grid.add(descArea, 1, 1);
        dlg.getDialogPane().setContent(grid);

        dlg.setResultConverter(btn -> btn == ButtonType.OK
                ? new ProjectInput(nameField.getText(), descArea.getText())
                : null);
        return dlg.showAndWait();
    }

    private void showError(String header, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Errore");
        alert.setHeaderText(header);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
