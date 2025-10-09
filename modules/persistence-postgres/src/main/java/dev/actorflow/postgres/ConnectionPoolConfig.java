package dev.actorflow.postgres;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import javax.sql.DataSource;

/**
 * Connection pool configuration for PostgreSQL using HikariCP.
 * 
 * Optimized for OLTP workload with frequent small transactions.
 */
public class ConnectionPoolConfig {
  
  private final String jdbcUrl;
  private final String username;
  private final String password;
  private final int maxPoolSize;
  private final int minIdle;
  
  public ConnectionPoolConfig(String jdbcUrl, String username, String password, 
                            int maxPoolSize, int minIdle) {
    this.jdbcUrl = jdbcUrl;
    this.username = username;
    this.password = password;
    this.maxPoolSize = maxPoolSize;
    this.minIdle = minIdle;
  }
  
  /**
   * Create a HikariCP data source with optimized settings.
   */
  public DataSource createDataSource() {
    HikariConfig config = new HikariConfig();
    
    // Basic connection settings
    config.setJdbcUrl(jdbcUrl);
    config.setUsername(username);
    config.setPassword(password);
    
    // Pool sizing
    config.setMaximumPoolSize(maxPoolSize);
    config.setMinimumIdle(minIdle);
    
    // Connection validation and timeouts
    config.setConnectionTestQuery("SELECT 1");
    config.setConnectionTimeout(30000);  // 30s to get connection
    config.setIdleTimeout(300000);       // 5min idle timeout
    config.setMaxLifetime(1800000);      // 30min max lifetime
    config.setValidationTimeout(5000);   // 5s validation timeout
    
    // Performance settings for OLTP workload
    config.setLeakDetectionThreshold(60000);  // 1min leak detection
    
    // PostgreSQL specific optimizations
    config.addDataSourceProperty("cachePrepStmts", "true");
    config.addDataSourceProperty("prepStmtCacheSize", "250");
    config.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");
    config.addDataSourceProperty("useServerPrepStmts", "true");
    config.addDataSourceProperty("reWriteBatchedInserts", "true");
    
    // Application settings
    config.setPoolName("ActorflowPool");
    config.setAutoCommit(true);  // Default autocommit for single operations
    
    return new HikariDataSource(config);
  }
  
  /**
   * Default configuration for development environment.
   */
  public static ConnectionPoolConfig development() {
    return new ConnectionPoolConfig(
        "jdbc:postgresql://localhost:5432/actorflow",
        "actorflow",
        "password",
        10,  // Small pool for dev
        2    // Minimum connections
    );
  }
  
  /**
   * Production configuration with larger pool.
   */
  public static ConnectionPoolConfig production(String jdbcUrl, String username, String password) {
    return new ConnectionPoolConfig(
        jdbcUrl,
        username,
        password,
        50,  // Larger pool for production
        10   // Higher minimum for responsiveness
    );
  }
}