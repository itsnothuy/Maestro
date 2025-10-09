package dev.actorflow.core;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CompletableFuture;
import java.time.Instant;

/**
 * Manages actor lifecycle and message dispatch.
 * 
 * Coordinates between message delivery, state persistence, and side-effect execution.
 */
public class ActorSystem {
  
  private final ConcurrentHashMap<String, Actor<?>> actors = new ConcurrentHashMap<>();
  private final SideEffectFence sideEffectFence;
  private final RetryPolicy retryPolicy;
  
  public ActorSystem(SideEffectFence sideEffectFence, RetryPolicy retryPolicy) {
    this.sideEffectFence = sideEffectFence;
    this.retryPolicy = retryPolicy;
  }
  
  /**
   * Register an actor for message processing.
   * 
   * @param actor Actor instance to register
   */
  public <M> void registerActor(Actor<M> actor) {
    String key = actorKey(actor.namespace(), actor.id());
    actors.put(key, actor);
  }
  
  /**
   * Unregister an actor (e.g., during shutdown or rebalancing).
   * 
   * @param namespace Actor's namespace
   * @param actorId Actor's ID
   */
  public void unregisterActor(String namespace, String actorId) {
    String key = actorKey(namespace, actorId);
    actors.remove(key);
  }
  
  /**
   * Dispatch a message to the appropriate actor.
   * 
   * @param namespace Target namespace
   * @param actorId Target actor ID
   * @param message Serialized message
   * @param enqueuedAt When message was originally enqueued
   * @return Future that completes when message processing is done
   */
  @SuppressWarnings("unchecked")
  public CompletableFuture<Void> dispatchMessage(
      String namespace, 
      String actorId, 
      byte[] message, 
      Instant enqueuedAt
  ) {
    String key = actorKey(namespace, actorId);
    Actor<?> actor = actors.get(key);
    
    if (actor == null) {
      return CompletableFuture.failedFuture(
          new IllegalArgumentException("No actor registered for: " + key)
      );
    }
    
    try {
      // TODO: Deserialize message based on actor.messageType()
      // For now, assume message is already deserialized
      Object deserializedMessage = deserializeMessage(message, actor.messageType());
      
      return ((Actor<Object>) actor).onMessage(deserializedMessage, enqueuedAt);
    } catch (Exception e) {
      return CompletableFuture.failedFuture(e);
    }
  }
  
  /**
   * Get current retry policy.
   */
  public RetryPolicy getRetryPolicy() {
    return retryPolicy;
  }
  
  /**
   * Get side effect fence for outbox operations.
   */
  public SideEffectFence getSideEffectFence() {
    return sideEffectFence;
  }
  
  private String actorKey(String namespace, String actorId) {
    return namespace + ":" + actorId;
  }
  
  // TODO: Implement proper message serialization/deserialization
  private Object deserializeMessage(byte[] message, Class<?> messageType) {
    throw new UnsupportedOperationException("Message deserialization not yet implemented");
  }
}