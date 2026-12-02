package ch.ivyteam.enginecockpit.system.database;

import java.sql.SQLException;

import ch.ivyteam.db.jdbc.DatabaseConnectionConfiguration;
import ch.ivyteam.db.jdbc.DatabaseUtil;

public class DatabaseCreator {

  public static void deleteTempDatabase() {
    deleteDb();
  }

  private static DatabaseConnectionConfiguration getDbConfig(String dbName) {
    var dbHost = System.getProperty("db.host", "db host not set via system property db.host");
    return new DatabaseConnectionConfiguration(
        "jdbc:postgresql://" + dbHost + ":5432/" + dbName,
        "org.postgresql.Driver", "postgres", "1234");
  }

  private static void deleteDb() {
    // PostgreSQL cannot drop the database that the current connection is using.
    try (var connection = DatabaseUtil.openConnection(getDbConfig("postgres"))) {
      try (var stmt = connection.createStatement()) {
        stmt.execute("SELECT pg_terminate_backend(pid) FROM pg_stat_activity "
            + "WHERE datname = 'temp' AND pid <> pg_backend_pid()");
        stmt.execute("DROP DATABASE temp");
      }
    } catch (SQLException _) {}
  }
}
