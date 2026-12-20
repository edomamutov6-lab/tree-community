/**
 * Garden Registry - the Capstone Project app.
 *
 * <p>{@link kg.ecla.garden.GardenApp} opens the database, then loads {@code main.fxml}.
 * {@link kg.ecla.garden.Launcher} is the entry point of the single runnable jar.
 *
 * <p>Layers, from the window down to the database:
 * <ol>
 *   <li>{@code kg.ecla.garden.controller} - FXML controllers (UI layer)</li>
 *   <li>{@code kg.ecla.garden.service} - input checks and rules (business layer)</li>
 *   <li>{@code kg.ecla.garden.db} - all JDBC queries (data layer)</li>
 *   <li>{@code kg.ecla.garden.model} - plain data classes shared by all layers</li>
 * </ol>
 */
package kg.ecla.garden;
