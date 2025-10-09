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
 * Repository for actor mailbox operations using PostgreSQL SKIP LOCKED pattern.
 * 
 * Implements work-stealing algorithm to avoid duplicate processing and head-of-line blocking.
 */
public class MailboxRepository {
  
  private final DataSource dataSource;
  
  public MailboxRepository(DataSource dataSource) {
    this.dataSource = dataSource;
  }
  
  /**
   * Add a message to an actor's mailbox.
   * 
   * @param namespace Actor's namespace (e.g., "dev")
   * @param actorId Target actor ID
   * @param shardId Shard for work distribution
   * @param payload Serialized message content
   * @param availableAt When message becomes available for processing
   * @return Message ID
   */
  public long enqueueMessage(String namespace, String actorId, String shardId, 
                           byte[] payload, Instant availableAt) throws SQLException {
    String sql = """
        INSERT INTO actor_mailbox (namespace, actor_id, shard_id, payload, available_at)
        VALUES (?, ?, ?, ?, ?)
        RETURNING msg_id
        """;
    
    try (Connection conn = dataSource.getConnection();
         PreparedStatement stmt = conn.prepareStatement(sql)) {
      
      stmt.setString(1, namespace);
      stmt.setString(2, actorId);
      stmt.setString(3, shardId);
      stmt.setBytes(4, payload);
      stmt.setTimestamp(5, Timestamp.from(availableAt));
      
      try (ResultSet rs = stmt.executeQuery()) {
        if (rs.next()) {
          return rs.getLong("msg_id");
        }
        throw new SQLException("Failed to get generated message ID");
      }
    }
  }
  
  /**
   * Claim a batch of messages for processing using SKIP LOCKED.
   * 
   * This is the core work-stealing algorithm that prevents duplicates
   * and enables horizontal scaling.
   * 
   * @param namespace Namespace to claim from
   * @param shardId Shard to claim from
   * @param workerId Worker claiming the messages
   * @param batchSize Maximum messages to claim
   * @return List of claimed messages
   */
  public List<ClaimedMessage> claimMessages(String namespace, String shardId, 
                                          String workerId, int batchSize) throws SQLException {
    String sql = """
        WITH claimed AS (
          SELECT msg_id
          FROM actor_mailbox
          WHERE namespace = ? 
            AND shard_id = ? 
            AND available_at <= now()
            AND claimed_by IS NULL
          ORDER BY available_at, msg_id
          FOR UPDATE SKIP LOCKED
          LIMIT ?
        )
        UPDATE actor_mailbox
        SET attempts = attempts + 1,
            claimed_by = ?,
            claimed_at = now()
        WHERE msg_id IN (SELECT msg_id FROM claimed)
        RETURNING msg_id, actor_id, payload, attempts, claimed_at
        """;
    
    try (Connection conn = dataSource.getConnection();
         PreparedStatement stmt = conn.prepareStatement(sql)) {
      
      stmt.setString(1, namespace);
      stmt.setString(2, shardId);
      stmt.setInt(3, batchSize);
      stmt.setString(4, workerId);
      
      List<ClaimedMessage> messages = new ArrayList<>();
      try (ResultSet rs = stmt.executeQuery()) {
        while (rs.next()) {
          messages.add(new ClaimedMessage(
              rs.getLong("msg_id"),
              rs.getString("actor_id"),
              rs.getBytes("payload"),
              rs.getInt("attempts"),
              rs.getTimestamp("claimed_at").toInstant()
          ));
        }
      }
      
      return messages;
    }
  }
  
  /**
   * Mark a message as successfully processed and remove it.
   * 
   * @param messageId Message to acknowledge
   */
  public void acknowledgeMessage(long messageId) throws SQLException {
    String sql = "DELETE FROM actor_mailbox WHERE msg_id = ?";
    
    try (Connection conn = dataSource.getConnection();
         PreparedStatement stmt = conn.prepareStatement(sql)) {
      
      stmt.setLong(1, messageId);
      int affected = stmt.executeUpdate();
      
      if (affected == 0) {
        throw new SQLException("Message not found: " + messageId);
      }
    }
  }
  
  /**
   * Mark a message as failed and schedule for retry or DLQ.
   * 
   * @param messageId Message that failed
   * @param retryAt When to retry (null for immediate DLQ)
   * @param dlqReason Reason for DLQ (if retryAt is null)
   */
  public void markMessageFailed(long messageId, Instant retryAt, String dlqReason) throws SQLException {
    if (retryAt != null) {
      // Schedule for retry
      String sql = """
          UPDATE actor_mailbox 
          SET available_at = ?, claimed_by = NULL, claimed_at = NULL
          WHERE msg_id = ?
          """;
      
      try (Connection conn = dataSource.getConnection();
           PreparedStatement stmt = conn.prepareStatement(sql)) {
        
        stmt.setTimestamp(1, Timestamp.from(retryAt));
        stmt.setLong(2, messageId);
        stmt.executeUpdate();
      }
    } else {
      // Move to DLQ (createDlq=true)
      moveToDlq(messageId, dlqReason);
    }
  }
  
  /**
   * Move a message to the dead letter queue.
   * 
   * @param messageId Message to move
   * @param reason Failure reason
   */
  private void moveToDlq(long messageId, String reason) throws SQLException {
    String selectSql = """
        SELECT namespace, actor_id, shard_id, payload, attempts, created_at
        FROM actor_mailbox 
        WHERE msg_id = ?
        """;
    
    String insertDlqSql = """
        INSERT INTO actor_dlq (namespace, actor_id, shard_id, payload, attempts, 
                              failed_at, reason, original_msg_id)
        VALUES (?, ?, ?, ?, ?, now(), ?, ?)
        """;
    
    String deleteSql = "DELETE FROM actor_mailbox WHERE msg_id = ?";
    
    try (Connection conn = dataSource.getConnection()) {
      conn.setAutoCommit(false);
      
      try {
        // Get original message
        String namespace, actorId, shardId;
        byte[] payload;
        int attempts;
        
        try (PreparedStatement selectStmt = conn.prepareStatement(selectSql)) {
          selectStmt.setLong(1, messageId);
          try (ResultSet rs = selectStmt.executeQuery()) {
            if (!rs.next()) {
              throw new SQLException("Message not found: " + messageId);
            }
            namespace = rs.getString("namespace");
            actorId = rs.getString("actor_id");
            shardId = rs.getString("shard_id");
            payload = rs.getBytes("payload");
            attempts = rs.getInt("attempts");
          }
        }
        
        // Insert into DLQ
        try (PreparedStatement insertStmt = conn.prepareStatement(insertDlqSql)) {
          insertStmt.setString(1, namespace);
          insertStmt.setString(2, actorId);
          insertStmt.setString(3, shardId);
          insertStmt.setBytes(4, payload);
          insertStmt.setInt(5, attempts);
          insertStmt.setString(6, reason);
          insertStmt.setLong(7, messageId);
          insertStmt.executeUpdate();
        }
        
        // Remove from mailbox
        try (PreparedStatement deleteStmt = conn.prepareStatement(deleteSql)) {
          deleteStmt.setLong(1, messageId);
          deleteStmt.executeUpdate();
        }
        
        conn.commit();
      } catch (SQLException e) {
        conn.rollback();
        throw e;
      }
    }
  }
  
  /**
   * Get mailbox depth for monitoring.
   * 
   * @param namespace Namespace to check
   * @return Number of pending messages
   */
  public long getMailboxDepth(String namespace) throws SQLException {
    String sql = """
        SELECT COUNT(*) as depth
        FROM actor_mailbox 
        WHERE namespace = ? AND claimed_by IS NULL
        """;
    
    try (Connection conn = dataSource.getConnection();
         PreparedStatement stmt = conn.prepareStatement(sql)) {
      
      stmt.setString(1, namespace);
      try (ResultSet rs = stmt.executeQuery()) {
        if (rs.next()) {
          return rs.getLong("depth");
        }
        return 0;
      }
    }
  }
  
  /**
   * A message claimed for processing.
   */
  public record ClaimedMessage(
      long messageId,
      String actorId,
      byte[] payload,
      int attempts,
      Instant claimedAt
  ) {}
}