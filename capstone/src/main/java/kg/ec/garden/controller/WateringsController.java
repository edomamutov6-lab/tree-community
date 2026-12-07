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
import kg.ec.garden.model.Watering;
import kg.ec.garden.service.GardenService;

/** Waterings tab: record that a member watered a tree, see all waterings. */
public class WateringsController {

    @FXML private ComboBox<Tree> treeBox;
    @FXML private ComboBox<Member> memberBox;
    @FXML private DatePicker datePicker;
    @FXML private TextField litersField;
    @FXML private Label status;
    @FXML private TableView<Watering> table;

    private GardenService service;

    void init(GardenService service) {
        this.service = service;
        datePicker.setValue(LocalDate.now());
        refresh();
    }

    void refresh() {
        try {
            treeBox.setItems(FXCollections.observableArrayList(service.trees()));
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
        } catch (RuntimeException e) {
            Messages.show(status, e);
        }
    }
}
