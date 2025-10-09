package dev.actorflow.kafka;

import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

/**
 * Handles dead letter queue operations (createDlq=true).
 * 
 * Manages failed message routing and replay functionality.
 */
public class DlqHandler {
  
  private static final Logger logger = LoggerFactory.getLogger(DlqHandler.class);
  
  private final KafkaProducer<String, byte[]> producer;
  
  public DlqHandler(KafkaProducer<String, byte[]> producer) {
    this.producer = producer;
  }
  
  /**
   * Send a failed message to the DLQ topic.
   * 
   * @param namespace Source namespace
   * @param actorId Actor that failed to process the message
   * @param originalPayload Original message payload
   * @param failureReason Why the message failed
   * @param attempts Number of attempts made
   * @param originalOffset Original Kafka offset (for correlation)
   * @return Future with DLQ record metadata
   */
  public CompletableFuture<RecordMetadata> sendToDlq(
      String namespace,
      String actorId, 
      byte[] originalPayload,
      String failureReason,
      int attempts,
      long originalOffset
  ) {
    String dlqTopic = KafkaProducerFactory.topicName(namespace, "dlq");
    String messageKey = KafkaProducerFactory.messageKey(namespace, actorId);
    
    // Create DLQ message with metadata
    DlqMessage dlqMessage = new DlqMessage(
        originalPayload,
        failureReason,
        attempts,
        originalOffset,
        Instant.now()
    );
    
    byte[] dlqPayload = serializeDlqMessage(dlqMessage);
    
    ProducerRecord<String, byte[]> record = new ProducerRecord<>(
        dlqTopic,
        messageKey,
        dlqPayload
    );
    
    // Add headers for better observability
    record.headers().add("dlq.reason", failureReason.getBytes());
    record.headers().add("dlq.attempts", String.valueOf(attempts).getBytes());
    record.headers().add("dlq.original_offset", String.valueOf(originalOffset).getBytes());
    record.headers().add("dlq.timestamp", Instant.now().toString().getBytes());
    
    CompletableFuture<RecordMetadata> future = new CompletableFuture<>();
    
    producer.send(record, (metadata, exception) -> {
      if (exception != null) {
        logger.error("Failed to send message to DLQ topic: {}", dlqTopic, exception);
        future.completeExceptionally(exception);
      } else {
        logger.info("Message sent to DLQ: topic={}, partition={}, offset={}, key={}", 
                   metadata.topic(), metadata.partition(), metadata.offset(), messageKey);
        future.complete(metadata);
      }
    });
    
    return future;
  }
  
  /**
   * Replay a message from DLQ back to the work topic.
   * 
   * @param namespace Target namespace
   * @param actorId Target actor
   * @param payload Message payload to replay
   * @return Future with replay record metadata
   */
  public CompletableFuture<RecordMetadata> replayMessage(
      String namespace,
      String actorId,
      byte[] payload
  ) {
    String workTopic = KafkaProducerFactory.topicName(namespace, "work");
    String messageKey = KafkaProducerFactory.messageKey(namespace, actorId);
    
    ProducerRecord<String, byte[]> record = new ProducerRecord<>(
        workTopic,
        messageKey,
        payload
    );
    
    // Mark as replayed message
    record.headers().add("replayed", "true".getBytes());
    record.headers().add("replayed_at", Instant.now().toString().getBytes());
    
    CompletableFuture<RecordMetadata> future = new CompletableFuture<>();
    
    producer.send(record, (metadata, exception) -> {
      if (exception != null) {
        logger.error("Failed to replay message to work topic: {}", workTopic, exception);
        future.completeExceptionally(exception);
      } else {
        logger.info("Message replayed: topic={}, partition={}, offset={}, key={}", 
                   metadata.topic(), metadata.partition(), metadata.offset(), messageKey);
        future.complete(metadata);
      }
    });
    
    return future;
  }
  
  /**
   * Check if a topic is a DLQ topic.
   */
  public static boolean isDlqTopic(String topicName) {
    return topicName.contains(".dlq");
  }
  
  /**
   * Extract namespace from DLQ topic name.
   * 
   * @param dlqTopic Topic name like "af.dev.dlq"
   * @return Namespace like "dev"
   */
  public static String extractNamespace(String dlqTopic) {
    if (!isDlqTopic(dlqTopic)) {
      throw new IllegalArgumentException("Not a DLQ topic: " + dlqTopic);
    }
    
    String[] parts = dlqTopic.split("\\.");
    if (parts.length != 3 || !parts[0].equals("af") || !parts[2].equals("dlq")) {
      throw new IllegalArgumentException("Invalid DLQ topic format: " + dlqTopic);
    }
    
    return parts[1];
  }
  
  // TODO: Implement proper DLQ message serialization
  private byte[] serializeDlqMessage(DlqMessage message) {
    // Simple JSON serialization for now
    String json = String.format(
        "{\"payload\":\"%s\",\"reason\":\"%s\",\"attempts\":%d,\"originalOffset\":%d,\"failedAt\":\"%s\"}",
        java.util.Base64.getEncoder().encodeToString(message.originalPayload()),
        message.failureReason(),
        message.attempts(),
        message.originalOffset(),
        message.failedAt()
    );
    return json.getBytes();
  }
  
  /**
   * DLQ message wrapper with metadata.
   */
  public record DlqMessage(
      byte[] originalPayload,
      String failureReason,
      int attempts,
      long originalOffset,
      Instant failedAt
  ) {}
}