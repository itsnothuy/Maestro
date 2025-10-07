// modules/actor-core/src/main/java/dev/actorflow/core/Actor.java
package dev.actorflow.core;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;

public interface Actor<M> {
  String id();
  CompletableFuture<Void> onMessage(M msg, Instant enqueuedAt);
}
