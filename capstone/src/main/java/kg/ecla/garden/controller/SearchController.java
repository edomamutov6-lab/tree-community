package kg.ecla.garden.controller;

import java.io.File;
import java.util.List;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.stage.FileChooser;
import kg.ecla.garden.model.Member;
import kg.ecla.garden.model.Tree;
import kg.ecla.garden.model.Watering;
import kg.ecla.garden.service.GardenService;

/** Search tab: find trees by species or location and by who planted them; see a tree's waterings; export to CSV. */
public class SearchController {

    @FXML private TextField searchField;
    @FXML private ComboBox<Member> memberBox;
    @FXML private Label status;
    @FXML private TableView<Tree> results;
    @FXML private Label details;
    @FXML private TableView<Watering> history;

    private GardenService service;

    void init(GardenService service) {
        this.service = service;
        // an empty choice (null) means "planted by anyone"
        memberBox.setButtonCell(new ListCell<>() {
            @Override protected void updateItem(Member m, boolean empty) {
                super.updateItem(m, empty);
                setText(m == null ? "Anyone" : m.toString());
            }
        });
        memberBox.setCellFactory(list -> new ListCell<>() {
            @Override protected void updateItem(Member m, boolean empty) {
                super.updateItem(m, empty);
                setText(empty ? null : m == null ? "Anyone" : m.toString());
            }
        });
        results.getSelectionModel().selectedItemProperty().addListener((obs, old, tree) -> showTree(tree));
        refresh();
    }

    void refresh() {
        try {
            Member chosen = memberBox.getValue();
            List<Member> members = service.members();
            memberBox.setItems(FXCollections.observableArrayList(members));
            memberBox.getItems().add(0, null);
            memberBox.setValue(chosen == null ? null
                    : members.stream().filter(m -> m.getId() == chosen.getId()).findFirst().orElse(null));
            onSearch();
        } catch (RuntimeException e) {
            Messages.show(status, e);
        }
    }

    @FXML private void onSearch() {
        try {
            List<Tree> found = service.searchTrees(searchField.getText(), memberBox.getValue());
            results.setItems(FXCollections.observableArrayList(found));
            if (found.isEmpty()) Messages.problem(status, "No trees found. Try another word or \"Anyone\".");
            else Messages.ok(status, found.size() + " tree(s) found.");
            showTree(null);
        } catch (RuntimeException e) {
            Messages.show(status, e);
        }
    }

    @FXML private void onClear() {
        searchField.clear();
        memberBox.setValue(null);
        onSearch();
    }

    /** Saves the trees in the result table to a CSV file the user picks. */
    @FXML private void onExport() {
        try {
            if (results.getItems().isEmpty()) {
                Messages.problem(status, "Nothing to export: search for some trees first.");
                return;
            }
            FileChooser chooser = new FileChooser();
            chooser.setTitle("Export trees");
            chooser.setInitialFileName("trees.csv");
            chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV file", "*.csv"));
            File file = chooser.showSaveDialog(results.getScene().getWindow());
            if (file == null) return; // the user pressed Cancel
            service.exportCsv(results.getItems(), file.toPath());
            Messages.ok(status, results.getItems().size() + " tree(s) exported to " + file.getName() + ".");
        } catch (RuntimeException e) {
            Messages.show(status, e);
        }
    }

    /** Shows the waterings of the selected tree. */
    private void showTree(Tree tree) {
        if (tree == null) {
            details.setText("Select a tree to see its waterings.");
            history.getItems().clear();
            return;
        }
        try {
            List<Watering> list = service.waterings(tree);
            history.setItems(FXCollections.observableArrayList(list));
            details.setText(tree + ": watered " + list.size() + " time(s), "
                    + service.totalLiters(tree).stripTrailingZeros().toPlainString() + " liters in total.");
        } catch (RuntimeException e) {
            Messages.show(status, e);
        }
    }

    /** Logout: removes every value shown on this tab, so nothing of the user stays on screen or in the lists. */
    void clear() {
        results.getItems().clear();
        history.getItems().clear();
        memberBox.getItems().clear();
        searchField.clear();
        details.setText("");
        service = null;
    }
}
