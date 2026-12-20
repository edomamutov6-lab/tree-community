package kg.ecla.garden.controller;

import java.util.function.Consumer;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import kg.ecla.garden.db.GardenDAO;
import kg.ecla.garden.model.Tree;
import kg.ecla.garden.service.GardenService;

/** Dashboard tab: four totals, a pie chart of species, a bar chart of liters per member, thirsty trees. */
public class DashboardController {

    @FXML private Label membersCount;
    @FXML private Label treesCount;
    @FXML private Label wateringsCount;
    @FXML private Label litersCount;
    @FXML private PieChart speciesChart;
    @FXML private BarChart<String, Number> litersChart;
    @FXML private ListView<Tree> thirstyList;
    @FXML private Label status;

    private GardenService service;
    private Consumer<Tree> onWater = tree -> { };

    /** What "Water selected tree" does (the main window opens the Waterings form). */
    void setOnWater(Consumer<Tree> action) {
        onWater = action;
    }

    void init(GardenService service) {
        this.service = service;
        litersChart.setAnimated(false); // redraws cleanly when the data changes
        speciesChart.setAnimated(false);
        thirstyList.setCellFactory(list -> new ListCell<>() {
            @Override protected void updateItem(Tree t, boolean empty) {
                super.updateItem(t, empty);
                setText(empty || t == null ? null : thirstyLine(t));
            }
        });
        thirstyList.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) onWater(); // double click = water it
        });
        refresh();
    }

    /** Reads everything again from the database. */
    @FXML void refresh() {
        try {
            double[] t = service.totals();
            membersCount.setText(String.valueOf((long) t[0]));
            treesCount.setText(String.valueOf((long) t[1]));
            wateringsCount.setText(String.valueOf((long) t[2]));
            litersCount.setText(t[3] == Math.rint(t[3]) ? String.valueOf((long) t[3]) : String.format("%.1f", t[3]));

            speciesChart.getData().clear();
            for (GardenDAO.Count c : service.treesBySpecies()) {
                speciesChart.getData().add(new PieChart.Data(c.label() + " (" + (long) c.value() + ")", c.value()));
            }

            XYChart.Series<String, Number> series = new XYChart.Series<>();
            for (GardenDAO.Count c : service.litersByMember()) series.getData().add(new XYChart.Data<>(c.label(), c.value()));
            litersChart.getData().setAll(series);

            thirstyList.setItems(FXCollections.observableArrayList(service.thirstyTrees()));
            status.setText("");
        } catch (RuntimeException e) {
            Messages.show(status, e);
        }
    }

    @FXML private void onWater() {
        Tree t = thirstyList.getSelectionModel().getSelectedItem();
        if (t == null) {
            Messages.problem(status, "Select a tree in the \"Needs water\" list first.");
            return;
        }
        onWater.accept(t);
    }

    private static String thirstyLine(Tree t) {
        return t + "   (planted by " + t.getMemberName() + ")";
    }

    /** Logout: removes every value shown on this tab, so nothing of the user stays on screen or in the lists. */
    void clear() {
        thirstyList.getItems().clear();
        speciesChart.getData().clear();
        litersChart.getData().clear();
        service = null;
    }
}
