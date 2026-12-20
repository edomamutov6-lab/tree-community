/**
 * Data layer. {@link kg.ecla.garden.db.GardenDAO} is the only class that talks to PostgreSQL:
 * it keeps the connection settings (db.properties) and runs every query with a PreparedStatement.
 * Database errors become a {@link kg.ecla.garden.db.DataException} with a message for the user.
 */
package kg.ecla.garden.db;
