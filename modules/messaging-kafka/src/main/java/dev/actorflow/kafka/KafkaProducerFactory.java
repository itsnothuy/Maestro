package dev.actorflow.kafka;

import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.apache.kafka.common.serialization.ByteArraySerializer;

import java.util.Properties;

/**
 * Factory for Kafka producers with at-least-once semantics.
 * 
 * EOS disabled (enableEos=false) - using idempotent producer only.
 */
public class KafkaProducerFactory {
  
  private final String bootstrapServers;
  private final boolean enableEos;
  
  public KafkaProducerFactory(String bootstrapServers, boolean enableEos) {
    this.bootstrapServers = bootstrapServers;
    this.enableEos = enableEos;
  }
  
  /**
   * Create a producer for sending messages to work topics.
   * 
   * Key format: "namespace:actorId" for per-actor ordering
   * Value: serialized message payload
   */
  public KafkaProducer<String, byte[]> createProducer() {
    Properties props = new Properties();
    
    // Basic configuration
    props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
    props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
    props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, ByteArraySerializer.class.getName());
    
    // Reliability settings (enableEos=false, so at-least-once only)
    props.put(ProducerConfig.ACKS_CONFIG, "all");  // Wait for all replicas
    props.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true);  // Prevent duplicates within session
    props.put(ProducerConfig.RETRIES_CONFIG, Integer.MAX_VALUE);  // Retry on transient failures
    
    if (enableEos) {
      // EOS settings - would enable transactions
      // Currently disabled per enableEos=false parameter
      props.put(ProducerConfig.MAX_IN_FLIGHT_REQUESTS_PER_CONNECTION, 1);
      // props.put(ProducerConfig.TRANSACTIONAL_ID_CONFIG, transactionalId);
    } else {
      // At-least-once settings (default)
      props.put(ProducerConfig.MAX_IN_FLIGHT_REQUESTS_PER_CONNECTION, 5);
    }
    
    // Performance tuning
    props.put(ProducerConfig.BATCH_SIZE_CONFIG, 16384);  // 16KB batches
    props.put(ProducerConfig.LINGER_MS_CONFIG, 5);  // Small latency for batching
    props.put(ProducerConfig.BUFFER_MEMORY_CONFIG, 33554432);  // 32MB buffer
    
    // Timeout settings
    props.put(ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG, 30000);  // 30s request timeout
    props.put(ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, 120000);  // 2min total delivery timeout
    
    return new KafkaProducer<>(props);
  }
  
  /**
   * Generate topic name for given namespace and topic type.
   * 
   * @param namespace Namespace (e.g., "dev")
   * @param topicType Type ("work", "dlq", "outbox")
   * @return Full topic name (e.g., "af.dev.work")
   */
  public static String topicName(String namespace, String topicType) {
    return String.format("af.%s.%s", namespace, topicType);
  }
  
  /**
   * Generate message key for per-actor ordering.
   * 
   * @param namespace Actor's namespace
   * @param actorId Actor's ID
   * @return Kafka key for partitioning (e.g., "dev:order-123")
   */
  public static String messageKey(String namespace, String actorId) {
    return namespace + ":" + actorId;
  }
}