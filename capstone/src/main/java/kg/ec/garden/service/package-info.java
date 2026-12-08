/**
 * Business layer. {@link kg.ec.garden.service.GardenService} checks every value the user typed
 * before anything is sent to the database, and throws a {@link kg.ec.garden.service.ValidationException}
 * that says which field to fix. It also builds reports and reads / writes CSV files.
 */
package kg.ec.garden.service;
