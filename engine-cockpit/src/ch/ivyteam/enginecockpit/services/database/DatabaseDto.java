package ch.ivyteam.enginecockpit.services.database;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.apache.commons.lang3.StringUtils;

import ch.ivyteam.enginecockpit.commons.Property;
import ch.ivyteam.enginecockpit.services.model.IService;
import ch.ivyteam.enginecockpit.util.DateUtil;
import ch.ivyteam.ivy.application.app.Application;
import ch.ivyteam.ivy.application.config.AppConfigEntity;
import ch.ivyteam.ivy.application.config.Config;
import ch.ivyteam.ivy.application.config.Meta;
import ch.ivyteam.ivy.database.restricted.io.DatabaseSerializer.Key;
import ch.ivyteam.ivy.db.Database;
import ch.ivyteam.ivy.db.IExternalDatabaseRuntimeConnection;
import ch.ivyteam.ivy.db.IStatementExecution;
import jakarta.ws.rs.core.UriBuilder;

public class DatabaseDto implements IService {
  private final String name;
  private String url;
  private String driver;
  private String userName;
  private String password;
  private int maxConnections;
  private final List<Property> properties;
  private boolean passwordChanged;

  public DatabaseDto(Database db) {
    this(db, Map.of());
  }

  public DatabaseDto(Database db, Application app) {
    this(db, new AppConfigEntity(Key.DBS, db.key(), Config.of(app), Key.URL)
        .properties(Key.PROPERTIES)
        .collect(Collectors.toMap(property -> property.name(), property -> property.meta())));
  }

  private DatabaseDto(Database db, Map<String, Meta> metas) {
    name = db.name();
    url = db.url();
    driver = db.driver();
    userName = db.user();
    password = db.password();
    maxConnections = db.maxConnections();
    properties = db.properties().stream()
        .map(entry -> new Property(entry.key(), entry.value(), metas.get(entry.key()), entry.isDefault()))
        .collect(Collectors.toList());
    passwordChanged = false;
  }

  public String getName() {
    return name;
  }

  public String getViewUrl(String app) {
    return UriBuilder.fromPath("database.xhtml")
        .queryParam("app", app)
        .queryParam("name", name)
        .build()
        .toString();
  }

  public String getUrl() {
    return url;
  }

  public void setUrl(String url) {
    this.url = url;
  }

  public String getDriver() {
    return driver;
  }

  public void setDriver(String driver) {
    this.driver = driver;
  }

  public String getUserName() {
    return userName;
  }

  public void setUserName(String userName) {
    this.userName = userName;
  }

  @Override
  public String getPassword() {
    return password;
  }

  public void setPassword(String password) {
    this.password = password;
    if (StringUtils.isNotBlank(password)) {
      passwordChanged = true;
    }
  }

  @Override
  public boolean passwordChanged() {
    return passwordChanged;
  }

  public int getMaxConnections() {
    return maxConnections;
  }

  public void setMaxConnections(int maxConnections) {
    this.maxConnections = maxConnections;
  }

  public List<Property> getProperties() {
    return properties;
  }

  public static class ExecStatement {

    private final String time;
    private final String execTime;
    private final String resultTime;
    private final String sql;
    private final String element;
    private final long rowsAffected;

    public ExecStatement(IStatementExecution statement) {
      time = DateUtil.formatDate(statement.getExecutionTimestamp());
      execTime = (double) statement.getExecutionTimeInMicroSeconds() / 1000 + "ms";
      resultTime = (double) statement.getReadingResultTimeInMicroSeconds() / 1000 + "ms";
      sql = statement.getSql();
      element = statement.getDatabaseElement().getProcessElementId();
      rowsAffected = statement.getRowsAffected();
    }

    public String getTime() {
      return time;
    }

    public String getExecTime() {
      return execTime;
    }

    public String getResultTime() {
      return resultTime;
    }

    public String getSql() {
      return sql;
    }

    public String getElement() {
      return element;
    }

    public long getRowsAffected() {
      return rowsAffected;
    }
  }

  public static class Connection {

    private final String lastUsed;
    private final boolean inUse;

    public Connection(IExternalDatabaseRuntimeConnection conn) {
      lastUsed = DateUtil.formatDate(conn.getLastUsed());
      inUse = conn.isInUse();
    }

    public String getLastUsed() {
      return lastUsed;
    }

    public boolean isInUse() {
      return inUse;
    }
  }
}
