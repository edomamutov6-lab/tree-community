/**
 * UI layer: one controller per FXML file (main window plus one per tab).
 * Controllers only react to events (button clicks, row selection, tab changes),
 * call {@link kg.ecla.garden.service.GardenService} and show the result or error message.
 * They never contain SQL.
 */
package kg.ecla.garden.controller;
