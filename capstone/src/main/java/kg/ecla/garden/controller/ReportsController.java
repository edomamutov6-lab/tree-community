package kg.ecla.garden.controller;

import java.io.File;
import java.time.LocalDate;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.stage.FileChooser;
import kg.ecla.garden.db.GardenDAO;
import kg.ecla.garden.model.Report;
import kg.ecla.garden.service.GardenService;

/**
 * Reports tab: choose a period (or a quick button), see totals, a line chart of liters per week,
 * which members watered most and which trees got most water; export the report to CSV.
 */
public class ReportsController {

    @FXML private DatePicker fromPicker;
    @FXML private DatePicker toPicker;
    @FXML private Label status;
    @FXML private Label wateringsCount;
    @FXML private Label litersCount;
    @FXML private Label perDay;
    @FXML private Label membersCount;
    @FXML private Label treesCount;
    @FXML private LineChart<String, Number> weekChart;
    @FXML private TableView<GardenDAO.Count> memberTable;
    @FXML private TableColumn<GardenDAO.Count, String> memberName;
    @FXML private TableColumn<GardenDAO.Count, Number> memberLiters;
    @FXML private TableView<GardenDAO.Count> treeTable;
    @FXML private TableColumn<GardenDAO.Count, String> treeName;
    @FXML private TableColumn<GardenDAO.Count, Number> treeLiters;

    private GardenService service;
    private Report shown;

    void init(GardenService service) {
        this.service = service;
        weekChart.setAnimated(false);
        memberName.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().label()));
        memberLiters.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().value()));
        treeName.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().label()));
        treeLiters.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().value()));
        onLast30();
    }

    void refresh() {
        onShow();
    }

    @FXML private void onLast30() {
        period(LocalDate.now().minusDays(29), LocalDate.now());
    }

    @FXML private void onThisMonth() {
        period(LocalDate.now().withDayOfMonth(1), LocalDate.now());
    }

    @FXML private void onThisYear() {
        period(LocalDate.now().withDayOfYear(1), LocalDate.now());
    }

    private void period(LocalDate from, LocalDate to) {
        fromPicker.setValue(from);
        toPicker.setValue(to);
        onShow();
    }

    /** Builds the report for the dates in the two pickers. */
    @FXML private void onShow() {
        try {
            Report r = service.report(fromPicker.getValue(), toPicker.getValue());
            shown = r;
            wateringsCount.setText(String.valueOf(r.waterings()));
            litersCount.setText(format(r.liters()));
            perDay.setText(format(Math.round(r.litersPerDay() * 10) / 10.0));
            membersCount.setText(String.valueOf(r.activeMembers()));
            treesCount.setText(String.valueOf(r.wateredTrees()));

            XYChart.Series<String, Number> series = new XYChart.Series<>();
            for (GardenDAO.Count c : r.byWeek()) series.getData().add(new XYChart.Data<>(c.label(), c.value()));
            weekChart.getData().setAll(series);

            memberTable.setItems(FXCollections.observableArrayList(r.byMember()));
            treeTable.setItems(FXCollections.observableArrayList(r.byTree()));
            Messages.ok(status, "Report for " + r.from() + " - " + r.to() + " (" + r.days() + " days).");
        } catch (RuntimeException e) {
            shown = null;
            Messages.show(status, e);
        }
    }

    @FXML private void onExport() {
        try {
            if (shown == null) {
                Messages.problem(status, "Build a report first (press Show).");
                return;
            }
            FileChooser chooser = new FileChooser();
            chooser.setTitle("Export report");
            chooser.setInitialFileName("report-" + shown.from() + "-" + shown.to() + ".csv");
            chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV file", "*.csv"));
            File file = chooser.showSaveDialog(weekChart.getScene().getWindow());
            if (file == null) return;
            service.exportReport(shown, file.toPath());
            Messages.ok(status, "Report saved to " + file.getName() + ".");
        } catch (RuntimeException e) {
            Messages.show(status, e);
        }
    }

    private static String format(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format("%.1f", v);
    }

    /** Logout: removes every value shown on this tab, so nothing of the user stays on screen or in the lists. */
    void clear() {
        memberTable.getItems().clear();
        treeTable.getItems().clear();
        weekChart.getData().clear();
        service = null;
    }
}
