package kg.ec.garden.controller;

import java.time.LocalDate;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import kg.ec.garden.model.Member;
import kg.ec.garden.model.Tree;
import kg.ec.garden.service.GardenService;

/** Trees tab: plant (add) a tree, see all trees, delete one. */
public class TreesController {

    @FXML private TextField speciesField;
    @FXML private TextField locationField;
    @FXML private DatePicker plantedPicker;
    @FXML private ComboBox<Member> memberBox;
    @FXML private Label status;
    @FXML private TableView<Tree> table;

    private GardenService service;

    void init(GardenService service) {
        this.service = service;
        plantedPicker.setValue(LocalDate.now());
        refresh();
    }

    void refresh() {
        try {
            Member chosen = memberBox.getValue();
            memberBox.setItems(FXCollections.observableArrayList(service.members()));
            if (chosen != null) {
                memberBox.getItems().stream().filter(m -> m.getId() == chosen.getId()).findFirst().ifPresent(memberBox::setValue);
            }
            table.setItems(FXCollections.observableArrayList(service.trees()));
        } catch (RuntimeException e) {
            Messages.show(status, e);
        }
    }

    @FXML private void onAdd() {
        try {
            int id = service.addTree(speciesField.getText(), locationField.getText(),
                    plantedPicker.getValue(), memberBox.getValue());
            Messages.ok(status, "Tree #" + id + " (" + speciesField.getText().strip() + ") added.");
            speciesField.clear();
            locationField.clear();
            refresh();
        } catch (RuntimeException e) {
            Messages.show(status, e);
        }
    }

    @FXML private void onDelete() {
        Tree selected = table.getSelectionModel().getSelectedItem();
        try {
            service.deleteTree(selected);
            refresh();
            Messages.ok(status, "Tree #" + selected.getId() + " and its waterings deleted.");
        } catch (RuntimeException e) {
            Messages.show(status, e);
        }
    }
}
