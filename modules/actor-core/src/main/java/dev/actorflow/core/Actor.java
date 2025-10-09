package dev.actorflow.core;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;

/**
 * Core actor interface for deterministic message processing.
 * 
 * Actors must be pure functions - no I/O operations allowed.
 * Side effects should be emitted via outbox pattern.
 * 
 * @param <M> Message type this actor processes
 */
public interface Actor<M> {
  
  /**
   * Unique identifier for this actor instance.
   * Used for message routing and state persistence.
   */
  String id();
  
  /**
   * Process a single message deterministically.
   * 
   * Implementation must be:
   * - Pure (no I/O, network calls, or external state mutation)
   * - Deterministic (same input always produces same result)
   * - Idempotent (safe to retry on failure)
   * 
   * @param msg Message to process
   * @param enqueuedAt When the message was originally enqueued
   * @return CompletableFuture that completes when processing is done
   */
  CompletableFuture<Void> onMessage(M msg, Instant enqueuedAt);
  
  /**
   * Get the namespace this actor belongs to.
   * Used for multi-tenancy and topic routing.
   * 
   * @return namespace identifier (e.g., "dev", "prod")
   */
  default String namespace() {
    return "dev";
  }
  
  /**
   * Get the message type this actor handles.
   * Used for serialization and routing.
   */
  Class<M> messageType();
}
