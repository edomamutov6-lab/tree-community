package kg.ec.garden.controller;

import javafx.collections.FXCollections;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import kg.ec.garden.model.Member;
import kg.ec.garden.service.GardenService;

/**
 * Members tab: add a member, or click a row to edit it; quick filter over the list; delete.
 */
public class MembersController {

    @FXML private Label formTitle;
    @FXML private TextField nameField;
    @FXML private TextField emailField;
    @FXML private Button addButton;
    @FXML private Button saveButton;
    @FXML private Label status;
    @FXML private TextField filterField;
    @FXML private Label countLabel;
    @FXML private TableView<Member> table;

    private GardenService service;
    private FilteredList<Member> shown = new FilteredList<>(FXCollections.observableArrayList());

    void init(GardenService service) {
        this.service = service;
        // clicking a row puts it into the form for editing
        table.getSelectionModel().selectedItemProperty().addListener((obs, old, m) -> edit(m));
        // the filter works on the loaded list while you type
        filterField.textProperty().addListener((obs, old, text) -> applyFilter());
        refresh();
    }

    void refresh() {
        try {
            shown = new FilteredList<>(FXCollections.observableArrayList(service.members()));
            table.setItems(shown);
            applyFilter();
        } catch (RuntimeException e) {
            Messages.show(status, e);
        }
    }

    private void applyFilter() {
        String f = filterField.getText() == null ? "" : filterField.getText().strip().toLowerCase();
        shown.setPredicate(m -> f.isEmpty() || m.getName().toLowerCase().contains(f) || m.getEmail().contains(f));
        countLabel.setText(shown.size() + " of " + shown.getSource().size());
    }

    private void edit(Member m) {
        boolean editing = m != null;
        formTitle.setText(editing ? "Edit member #" + m.getId() : "Add a member");
        saveButton.setDisable(!editing);
        addButton.setDefaultButton(!editing);
        saveButton.setDefaultButton(editing);
        if (editing) {
            nameField.setText(m.getName());
            emailField.setText(m.getEmail());
        }
    }

    @FXML private void onAdd() {
        try {
            Member m = service.addMember(nameField.getText(), emailField.getText());
            onClear();
            refresh();
            Messages.ok(status, "Member " + m.getName() + " added.");
            nameField.requestFocus();
        } catch (RuntimeException e) {
            Messages.show(status, e);
        }
    }

    @FXML private void onSave() {
        try {
            Member m = service.updateMember(table.getSelectionModel().getSelectedItem(), nameField.getText(), emailField.getText());
            onClear();
            refresh();
            Messages.ok(status, "Member #" + m.getId() + " saved.");
        } catch (RuntimeException e) {
            Messages.show(status, e);
        }
    }

    @FXML private void onClear() {
        table.getSelectionModel().clearSelection();
        nameField.clear();
        emailField.clear();
        edit(null);
    }

    @FXML private void onDelete() {
        Member selected = table.getSelectionModel().getSelectedItem();
        try {
            service.deleteMember(selected);
            onClear();
            refresh();
            Messages.ok(status, "Member " + selected.getName() + " deleted.");
        } catch (RuntimeException e) {
            Messages.show(status, e);
        }
    }
}
