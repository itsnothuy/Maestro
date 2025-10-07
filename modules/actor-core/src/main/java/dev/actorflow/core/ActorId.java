package dev.actorflow.core;

public record ActorId(String namespace, String id) {
  public String key() { return namespace + ":" + id; } // Kafka key
}
