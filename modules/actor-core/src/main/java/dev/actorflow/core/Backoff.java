package dev.actorflow.core;

import java.time.Duration;

public final class Backoff {
  private Backoff() {}
  public static Duration expoJitter(int attempt, Duration base, Duration max) {
    long backoff = (long) (base.toMillis() * Math.pow(2.0, Math.max(0, attempt - 1)));
    backoff = Math.min(backoff, max.toMillis());
    // full jitter
    long jitter = (long) (Math.random() * backoff);
    return Duration.ofMillis(jitter);
  }
}
