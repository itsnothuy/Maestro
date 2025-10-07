package dev.actorflow.pg;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public final class MailboxRepository {
  private final DataSourceProvider dsp;
  public record Msg(long msgId, String namespace, String actorId, byte[] payload, Timestamp availableAt, int attempts) {}

  public MailboxRepository(DataSourceProvider dsp) { this.dsp = dsp; }

  /** Claim up to batch messages for a shard using SKIP LOCKED to avoid duplicate work. */
  public List<Msg> claim(String shardId, int batch) throws SQLException {
    String sql = """
        WITH cte AS (
          SELECT msg_id
          FROM actor_mailbox
          WHERE shard_id = ? AND available_at <= now()
          ORDER BY msg_id
          FOR UPDATE SKIP LOCKED
          LIMIT ?
        )
        UPDATE actor_mailbox SET attempts = attempts + 1
        WHERE msg_id IN (SELECT msg_id FROM cte)
        RETURNING msg_id, namespace, actor_id, payload, available_at, attempts
      """;
    try (var c = dsp.get().getConnection(); var ps = c.prepareStatement(sql)) {
      ps.setString(1, shardId);
      ps.setInt(2, batch);
      try (var rs = ps.executeQuery()) {
        var out = new ArrayList<Msg>();
        while (rs.next()) {
          out.add(new Msg(
              rs.getLong("msg_id"),
              rs.getString("namespace"),
              rs.getString("actor_id"),
              rs.getBytes("payload"),
              rs.getTimestamp("available_at"),
              rs.getInt("attempts")));
        }
        return out;
      }
    }
  }
}
