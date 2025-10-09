-- Add DLQ support (createDlq=true)
-- Migration: V2__add_dlq_support.sql

-- Dead Letter Queue table for failed messages
CREATE TABLE IF NOT EXISTS actor_dlq (
  dlq_id     BIGSERIAL PRIMARY KEY,
  namespace  TEXT NOT NULL,
  actor_id   TEXT NOT NULL,
  shard_id   TEXT NOT NULL,
  payload    BYTEA NOT NULL,
  attempts   INT NOT NULL DEFAULT 0,
  failed_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
  reason     TEXT NOT NULL,
  original_msg_id BIGINT,
  replayed   BOOLEAN NOT NULL DEFAULT FALSE,
  replayed_at TIMESTAMPTZ
);

-- Index for DLQ queries by namespace and failed time
CREATE INDEX IF NOT EXISTS idx_dlq_namespace_failed ON actor_dlq(namespace, failed_at);

-- Index for replay operations
CREATE INDEX IF NOT EXISTS idx_dlq_replay ON actor_dlq(namespace, replayed) WHERE NOT replayed;

-- Add claimed_by and claimed_at columns to mailbox for tracking worker assignments
ALTER TABLE actor_mailbox 
ADD COLUMN IF NOT EXISTS claimed_by TEXT,
ADD COLUMN IF NOT EXISTS claimed_at TIMESTAMPTZ,
ADD COLUMN IF NOT EXISTS created_at TIMESTAMPTZ NOT NULL DEFAULT now();

-- Index for efficient cleanup of old claimed messages
CREATE INDEX IF NOT EXISTS idx_mailbox_claimed ON actor_mailbox(claimed_by, claimed_at) 
WHERE claimed_by IS NOT NULL;

-- Add DLQ-related columns to outbox table for side-effect reliability
ALTER TABLE outbox
ADD COLUMN IF NOT EXISTS attempts INT NOT NULL DEFAULT 0,
ADD COLUMN IF NOT EXISTS last_attempt TIMESTAMPTZ,
ADD COLUMN IF NOT EXISTS next_retry TIMESTAMPTZ;

-- Index for outbox retry processing
CREATE INDEX IF NOT EXISTS idx_outbox_retry ON outbox(namespace, next_retry) 
WHERE NOT delivered AND next_retry IS NOT NULL;