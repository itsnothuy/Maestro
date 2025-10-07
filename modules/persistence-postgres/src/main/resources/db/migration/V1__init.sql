CREATE TABLE IF NOT EXISTS actor_snapshot(
  namespace TEXT NOT NULL,
  actor_id  TEXT NOT NULL,
  version   BIGINT NOT NULL DEFAULT 0,
  state     BYTEA  NOT NULL,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  PRIMARY KEY(namespace, actor_id)
);

CREATE TABLE IF NOT EXISTS actor_events(
  namespace TEXT NOT NULL,
  actor_id  TEXT NOT NULL,
  seq       BIGSERIAL,
  event     BYTEA NOT NULL,
  ts        TIMESTAMPTZ NOT NULL DEFAULT now(),
  PRIMARY KEY(namespace, actor_id, seq)
);

CREATE TABLE IF NOT EXISTS actor_mailbox(
  shard_id   TEXT NOT NULL,
  msg_id     BIGSERIAL PRIMARY KEY,
  namespace  TEXT NOT NULL,
  actor_id   TEXT NOT NULL,
  payload    BYTEA NOT NULL,
  available_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  attempts   INT NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS idx_mailbox_shard_due ON actor_mailbox(shard_id, available_at);

CREATE TABLE IF NOT EXISTS durable_timers(
  shard_id   TEXT NOT NULL,
  timer_id   BIGSERIAL PRIMARY KEY,
  namespace  TEXT NOT NULL,
  actor_id   TEXT NOT NULL,
  name       TEXT NOT NULL,
  fire_at    TIMESTAMPTZ NOT NULL,
  attrs      JSONB NOT NULL DEFAULT '{}'::jsonb
);
CREATE INDEX IF NOT EXISTS idx_timers_shard_fire ON durable_timers(shard_id, fire_at);

CREATE TABLE IF NOT EXISTS outbox(
  namespace TEXT NOT NULL,
  actor_id  TEXT NOT NULL,
  effect_id TEXT NOT NULL,
  payload   BYTEA NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  delivered BOOLEAN NOT NULL DEFAULT FALSE,
  PRIMARY KEY(namespace, actor_id, effect_id)
);
