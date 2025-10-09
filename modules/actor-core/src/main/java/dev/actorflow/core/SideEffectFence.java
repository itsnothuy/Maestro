package dev.actorflow.core;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Manages outbox pattern for side-effects with idempotency guarantees.
 * 
 * Actors emit side-effects through this fence rather than performing I/O directly.
 * Separate executors drain the outbox and perform actual external operations.
 */
public interface SideEffectFence {
  
  /**
   * Record a side-effect for later execution.
   * 
   * @param actorId Actor that generated the effect
   * @param namespace Actor's namespace  
   * @param effectId Idempotency key (unique per actor)
   * @param payload Serialized effect data
   * @return Future that completes when effect is recorded (not executed)
   */
  CompletableFuture<Void> recordEffect(
      String actorId, 
      String namespace, 
      String effectId, 
      byte[] payload
  );
  
  /**
   * Claim pending effects for execution.
   * 
   * @param namespace Namespace to claim from
   * @param limit Maximum number of effects to claim
   * @return List of effects ready for execution
   */
  CompletableFuture<List<PendingEffect>> claimEffects(String namespace, int limit);
  
  /**
   * Mark an effect as successfully executed.
   * 
   * @param effectId The effect that was completed
   * @return Future that completes when effect is marked as delivered
   */
  CompletableFuture<Void> markDelivered(String effectId);
  
  /**
   * Mark an effect as failed and schedule for retry.
   * 
   * @param effectId The effect that failed
   * @param error Error details
   * @param retryAt When to retry the effect
   * @return Future that completes when effect is rescheduled
   */
  CompletableFuture<Void> markFailed(String effectId, String error, Instant retryAt);
  
  /**
   * A side-effect pending execution.
   */
  record PendingEffect(
      String effectId,
      String actorId,
      String namespace,
      byte[] payload,
      Instant createdAt,
      int attempts
  ) {}
}