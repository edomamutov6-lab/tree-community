package kg.ecla.garden.controller;

import java.time.LocalDate;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import kg.ecla.garden.model.Member;
import kg.ecla.garden.model.Tree;
import kg.ecla.garden.service.GardenService;

/** Trees tab: plant (add) a tree, or click a row to edit it; delete. */
public class TreesController {

    @FXML private Label formTitle;
    @FXML private TextField speciesField;
    @FXML private TextField locationField;
    @FXML private DatePicker plantedPicker;
    @FXML private ComboBox<Member> memberBox;
    @FXML private Button addButton;
    @FXML private Button saveButton;
    @FXML private Label status;
    @FXML private TableView<Tree> table;

    private GardenService service;

    void init(GardenService service) {
        this.service = service;
        plantedPicker.setValue(LocalDate.now());
        table.getSelectionModel().selectedItemProperty().addListener((obs, old, t) -> edit(t));
        refresh();
    }

    void refresh() {
        try {
            Member chosen = memberBox.getValue();
            memberBox.setItems(FXCollections.observableArrayList(service.members()));
            selectMember(chosen == null ? 0 : chosen.getId());
            table.setItems(FXCollections.observableArrayList(service.trees()));
        } catch (RuntimeException e) {
            Messages.show(status, e);
        }
    }

    private void selectMember(int id) {
        memberBox.setValue(memberBox.getItems().stream().filter(m -> m.getId() == id).findFirst().orElse(null));
    }

    private void edit(Tree t) {
        boolean editing = t != null;
        formTitle.setText(editing ? "Edit tree #" + t.getId() : "Plant a tree");
        saveButton.setDisable(!editing);
        addButton.setDefaultButton(!editing);
        saveButton.setDefaultButton(editing);
        if (editing) {
            speciesField.setText(t.getSpecies());
            locationField.setText(t.getLocation());
            plantedPicker.setValue(t.getPlantedOn());
            selectMember(t.getMemberId());
        }
    }

    @FXML private void onAdd() {
        try {
            int id = service.addTree(speciesField.getText(), locationField.getText(),
                    plantedPicker.getValue(), memberBox.getValue());
            Messages.ok(status, "Tree #" + id + " (" + speciesField.getText().strip() + ") added.");
            onClear();
            refresh();
        } catch (RuntimeException e) {
            Messages.show(status, e);
        }
    }

    @FXML private void onSave() {
        Tree selected = table.getSelectionModel().getSelectedItem();
        try {
            service.updateTree(selected, speciesField.getText(), locationField.getText(),
                    plantedPicker.getValue(), memberBox.getValue());
            Messages.ok(status, "Tree #" + selected.getId() + " saved.");
            onClear();
            refresh();
        } catch (RuntimeException e) {
            Messages.show(status, e);
        }
    }

    @FXML private void onClear() {
        table.getSelectionModel().clearSelection();
        speciesField.clear();
        locationField.clear();
        plantedPicker.setValue(LocalDate.now());
        edit(null);
    }

    @FXML private void onDelete() {
        Tree selected = table.getSelectionModel().getSelectedItem();
        if (selected != null && !Messages.confirm("Delete tree #" + selected.getId() + " (" + selected.getSpecies()
                + ")?\nAll its waterings will be deleted too.")) {
            return;
        }
        try {
            service.deleteTree(selected);
            onClear();
            refresh();
            Messages.ok(status, "Tree #" + selected.getId() + " and its waterings deleted.");
        } catch (RuntimeException e) {
            Messages.show(status, e);
        }
    }

    /** Logout: removes every value shown on this tab, so nothing of the user stays on screen or in the lists. */
    void clear() {
        table.getItems().clear();
        memberBox.getItems().clear();
        speciesField.clear();
        locationField.clear();
        service = null;
    }
}
