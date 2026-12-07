package kg.ec.garden.controller;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import kg.ec.garden.db.GardenDAO;
import kg.ec.garden.model.Tree;
import kg.ec.garden.service.GardenService;

/** Dashboard tab: four totals, a pie chart of species, a bar chart of liters per member, thirsty trees. */
public class DashboardController {

    @FXML private Label membersCount;
    @FXML private Label treesCount;
    @FXML private Label wateringsCount;
    @FXML private Label litersCount;
    @FXML private PieChart speciesChart;
    @FXML private BarChart<String, Number> litersChart;
    @FXML private ListView<String> thirstyList;
    @FXML private Label status;

    private GardenService service;

    void init(GardenService service) {
        this.service = service;
        litersChart.setAnimated(false); // redraws cleanly when the data changes
        speciesChart.setAnimated(false);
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

            thirstyList.setItems(FXCollections.observableArrayList(
                    service.thirstyTrees().stream().map(DashboardController::thirstyLine).toList()));
            status.setText("");
        } catch (RuntimeException e) {
            Messages.show(status, e);
        }
    }

    private static String thirstyLine(Tree t) {
        return t + "   (planted by " + t.getMemberName() + ")";
    }
}
