package dev.actorflow.pg;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;

public final class DataSourceProvider {
  private final HikariDataSource ds;

  public DataSourceProvider(String jdbcUrl, String user, String pass) {
    var cfg = new HikariConfig();
    cfg.setJdbcUrl(jdbcUrl);
    cfg.setUsername(user);
    cfg.setPassword(pass);
    cfg.setMaximumPoolSize(10);
    cfg.setMinimumIdle(1);
    this.ds = new HikariDataSource(cfg);
  }

  public DataSource get() { return ds; }
}
