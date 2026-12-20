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
import kg.ecla.garden.model.Watering;
import kg.ecla.garden.service.GardenService;

/** Waterings tab: record that a member watered a tree; click a row to edit or delete it; see all waterings. */
public class WateringsController {

    @FXML private Label formTitle;
    @FXML private Button addButton;
    @FXML private Button saveButton;
    @FXML private ComboBox<Tree> treeBox;
    @FXML private ComboBox<Member> memberBox;
    @FXML private DatePicker datePicker;
    @FXML private TextField litersField;
    @FXML private Label status;
    @FXML private TableView<Watering> table;

    private GardenService service;
    private Runnable onSaved = () -> { };

    /** Called after a watering is saved (the main window updates its reminder). */
    void setOnSaved(Runnable action) {
        onSaved = action;
    }

    /** Opens the form with this tree already chosen (from the Dashboard's "Needs water" list). */
    void chooseTree(Tree tree) {
        refresh();
        treeBox.getItems().stream().filter(t -> t.getId() == tree.getId()).findFirst().ifPresent(treeBox::setValue);
        datePicker.setValue(LocalDate.now());
        Messages.ok(status, tree + " needs water. Choose who watered it and how many liters.");
        memberBox.requestFocus();
    }

    void init(GardenService service) {
        this.service = service;
        datePicker.setValue(LocalDate.now());
        // clicking a row puts it into the form for editing
        table.getSelectionModel().selectedItemProperty().addListener((obs, old, w) -> edit(w));
        refresh();
    }

    private void edit(Watering w) {
        boolean editing = w != null;
        formTitle.setText(editing ? "Edit watering #" + w.getId() : "Record a watering");
        saveButton.setDisable(!editing);
        addButton.setDefaultButton(!editing);
        saveButton.setDefaultButton(editing);
        if (editing) {
            treeBox.getItems().stream().filter(t -> t.getId() == w.getTreeId()).findFirst().ifPresent(treeBox::setValue);
            memberBox.getItems().stream().filter(m -> m.getId() == w.getMemberId()).findFirst().ifPresent(memberBox::setValue);
            datePicker.setValue(w.getWateredOn());
            litersField.setText(w.getLiters().stripTrailingZeros().toPlainString());
        }
    }

    void refresh() {
        try {
            Tree chosen = treeBox.getValue();
            treeBox.setItems(FXCollections.observableArrayList(service.trees()));
            if (chosen != null) {
                treeBox.getItems().stream().filter(t -> t.getId() == chosen.getId()).findFirst().ifPresent(treeBox::setValue);
            }
            memberBox.setItems(FXCollections.observableArrayList(service.members()));
            table.setItems(FXCollections.observableArrayList(service.waterings(null)));
        } catch (RuntimeException e) {
            Messages.show(status, e);
        }
    }

    @FXML private void onAdd() {
        try {
            service.addWatering(treeBox.getValue(), memberBox.getValue(), datePicker.getValue(), litersField.getText());
            Messages.ok(status, "Watering of " + treeBox.getValue() + " saved.");
            litersField.clear();
            table.setItems(FXCollections.observableArrayList(service.waterings(null)));
            onSaved.run();
        } catch (RuntimeException e) {
            Messages.show(status, e);
        }
    }

    @FXML private void onSave() {
        Watering selected = table.getSelectionModel().getSelectedItem();
        try {
            service.updateWatering(selected, treeBox.getValue(), memberBox.getValue(), datePicker.getValue(), litersField.getText());
            onClear();
            table.setItems(FXCollections.observableArrayList(service.waterings(null)));
            Messages.ok(status, "Watering #" + selected.getId() + " saved.");
            onSaved.run();
        } catch (RuntimeException e) {
            Messages.show(status, e);
        }
    }

    @FXML private void onClear() {
        table.getSelectionModel().clearSelection();
        litersField.clear();
        datePicker.setValue(LocalDate.now());
        edit(null);
    }

    @FXML private void onDelete() {
        Watering selected = table.getSelectionModel().getSelectedItem();
        if (selected != null && !Messages.confirm("Delete the watering of " + selected.getTreeName() + " on "
                + selected.getWateredOn() + "?")) {
            return;
        }
        try {
            service.deleteWatering(selected);
            onClear();
            table.setItems(FXCollections.observableArrayList(service.waterings(null)));
            Messages.ok(status, "Watering #" + selected.getId() + " deleted.");
            onSaved.run();
        } catch (RuntimeException e) {
            Messages.show(status, e);
        }
    }

    /** Logout: removes every value shown on this tab, so nothing of the user stays on screen or in the lists. */
    void clear() {
        table.getItems().clear();
        treeBox.getItems().clear();
        memberBox.getItems().clear();
        litersField.clear();
        service = null;
    }
}
