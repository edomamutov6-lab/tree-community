package kg.ec.garden.controller;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import kg.ec.garden.model.Member;
import kg.ec.garden.service.GardenService;

/** Members tab: add a member, see all members, delete one. */
public class MembersController {

    @FXML private TextField nameField;
    @FXML private TextField emailField;
    @FXML private Label status;
    @FXML private TableView<Member> table;

    private GardenService service;

    void init(GardenService service) {
        this.service = service;
        refresh();
    }

    void refresh() {
        try {
            table.setItems(FXCollections.observableArrayList(service.members()));
        } catch (RuntimeException e) {
            Messages.show(status, e);
        }
    }

    @FXML private void onAdd() {
        try {
            Member m = service.addMember(nameField.getText(), emailField.getText());
            nameField.clear();
            emailField.clear();
            refresh();
            Messages.ok(status, "Member " + m.getName() + " added.");
            nameField.requestFocus();
        } catch (RuntimeException e) {
            Messages.show(status, e);
        }
    }

    @FXML private void onDelete() {
        Member selected = table.getSelectionModel().getSelectedItem();
        try {
            service.deleteMember(selected);
            refresh();
            Messages.ok(status, "Member " + selected.getName() + " deleted.");
        } catch (RuntimeException e) {
            Messages.show(status, e);
        }
    }
}
