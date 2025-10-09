package dev.actorflow.postgres;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;

/**
 * Repository for durable timer operations using PostgreSQL.
 * 
 * Implements efficient timer scheduling and firing with SKIP LOCKED pattern.
 */
public class TimerRepository {
  
  private final DataSource dataSource;
  
  public TimerRepository(DataSource dataSource) {
    this.dataSource = dataSource;
  }
  
  /**
   * Schedule a new timer.
   * 
   * @param namespace Timer's namespace
   * @param actorId Actor that owns the timer
   * @param timerName Timer identifier (unique per actor)
   * @param shardId Shard for work distribution
   * @param fireAt When to fire the timer
   * @param attributes Timer metadata (JSON)
   * @return Timer ID
   */
  public long scheduleTimer(String namespace, String actorId, String timerName,
                          String shardId, Instant fireAt, String attributes) throws SQLException {
    String sql = """
        INSERT INTO durable_timers (namespace, actor_id, name, shard_id, fire_at, attrs)
        VALUES (?, ?, ?, ?, ?, ?::jsonb)
        ON CONFLICT (namespace, actor_id, name) 
        DO UPDATE SET fire_at = EXCLUDED.fire_at, attrs = EXCLUDED.attrs
        RETURNING timer_id
        """;
    
    try (Connection conn = dataSource.getConnection();
         PreparedStatement stmt = conn.prepareStatement(sql)) {
      
      stmt.setString(1, namespace);
      stmt.setString(2, actorId);
      stmt.setString(3, timerName);
      stmt.setString(4, shardId);
      stmt.setTimestamp(5, Timestamp.from(fireAt));
      stmt.setString(6, attributes);
      
      try (ResultSet rs = stmt.executeQuery()) {
        if (rs.next()) {
          return rs.getLong("timer_id");
        }
        throw new SQLException("Failed to get generated timer ID");
      }
    }
  }
  
  /**
   * Claim timers ready to fire using SKIP LOCKED.
   * 
   * @param namespace Namespace to claim from
   * @param shardId Shard to claim from
   * @param batchSize Maximum timers to claim
   * @return List of timers ready to fire
   */
  public List<ReadyTimer> claimReadyTimers(String namespace, String shardId, 
                                         int batchSize) throws SQLException {
    String sql = """
        WITH claimed AS (
          SELECT timer_id
          FROM durable_timers
          WHERE namespace = ?
            AND shard_id = ?
            AND fire_at <= now()
          ORDER BY fire_at, timer_id
          FOR UPDATE SKIP LOCKED
          LIMIT ?
        )
        DELETE FROM durable_timers
        WHERE timer_id IN (SELECT timer_id FROM claimed)
        RETURNING timer_id, actor_id, name, fire_at, attrs
        """;
    
    try (Connection conn = dataSource.getConnection();
         PreparedStatement stmt = conn.prepareStatement(sql)) {
      
      stmt.setString(1, namespace);
      stmt.setString(2, shardId);
      stmt.setInt(3, batchSize);
      
      List<ReadyTimer> timers = new ArrayList<>();
      try (ResultSet rs = stmt.executeQuery()) {
        while (rs.next()) {
          timers.add(new ReadyTimer(
              rs.getLong("timer_id"),
              rs.getString("actor_id"),
              rs.getString("name"),
              rs.getTimestamp("fire_at").toInstant(),
              rs.getString("attrs")
          ));
        }
      }
      
      return timers;
    }
  }
  
  /**
   * Cancel a timer.
   * 
   * @param namespace Timer's namespace
   * @param actorId Actor ID
   * @param timerName Timer name
   * @return true if timer was cancelled, false if not found
   */
  public boolean cancelTimer(String namespace, String actorId, String timerName) throws SQLException {
    String sql = """
        DELETE FROM durable_timers
        WHERE namespace = ? AND actor_id = ? AND name = ?
        """;
    
    try (Connection conn = dataSource.getConnection();
         PreparedStatement stmt = conn.prepareStatement(sql)) {
      
      stmt.setString(1, namespace);
      stmt.setString(2, actorId);
      stmt.setString(3, timerName);
      
      return stmt.executeUpdate() > 0;
    }
  }
  
  /**
   * Get count of active timers for monitoring.
   * 
   * @param namespace Namespace to check
   * @return Number of scheduled timers
   */
  public long getActiveTimerCount(String namespace) throws SQLException {
    String sql = """
        SELECT COUNT(*) as count
        FROM durable_timers
        WHERE namespace = ?
        """;
    
    try (Connection conn = dataSource.getConnection();
         PreparedStatement stmt = conn.prepareStatement(sql)) {
      
      stmt.setString(1, namespace);
      try (ResultSet rs = stmt.executeQuery()) {
        if (rs.next()) {
          return rs.getLong("count");
        }
        return 0;
      }
    }
  }
  
  /**
   * Get timer lag statistics for monitoring.
   * 
   * @param namespace Namespace to check
   * @return Timer lag info (overdue count, max lag)
   */
  public TimerLagStats getTimerLagStats(String namespace) throws SQLException {
    String sql = """
        SELECT 
          COUNT(*) FILTER (WHERE fire_at <= now()) as overdue_count,
          EXTRACT(EPOCH FROM (now() - MIN(fire_at))) as max_lag_seconds
        FROM durable_timers
        WHERE namespace = ? AND fire_at <= now()
        """;
    
    try (Connection conn = dataSource.getConnection();
         PreparedStatement stmt = conn.prepareStatement(sql)) {
      
      stmt.setString(1, namespace);
      try (ResultSet rs = stmt.executeQuery()) {
        if (rs.next()) {
          return new TimerLagStats(
              rs.getLong("overdue_count"),
              rs.getDouble("max_lag_seconds")
          );
        }
        return new TimerLagStats(0, 0.0);
      }
    }
  }
  
  /**
   * A timer ready to fire.
   */
  public record ReadyTimer(
      long timerId,
      String actorId,
      String timerName,
      Instant scheduledFireAt,
      String attributes
  ) {}
  
  /**
   * Timer lag statistics for monitoring.
   */
  public record TimerLagStats(
      long overdueCount,
      double maxLagSeconds
  ) {}
}