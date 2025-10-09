package dev.actorflow.kafka;

import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.ByteArrayDeserializer;

import java.util.Properties;

/**
 * Factory for Kafka consumers with manual commit control.
 * 
 * Consumers use manual commit to ensure messages are only acknowledged 
 * after successful persistence to PostgreSQL.
 */
public class KafkaConsumerFactory {
  
  private final String bootstrapServers;
  private final String consumerGroup;
  
  public KafkaConsumerFactory(String bootstrapServers, String consumerGroup) {
    this.bootstrapServers = bootstrapServers;
    this.consumerGroup = consumerGroup;
  }
  
  /**
   * Create a consumer for work topics.
   * 
   * Key: "namespace:actorId" 
   * Value: serialized message payload
   */
  public KafkaConsumer<String, byte[]> createConsumer() {
    Properties props = new Properties();
    
    // Basic configuration
    props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
    props.put(ConsumerConfig.GROUP_ID_CONFIG, consumerGroup);
    props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
    props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, ByteArrayDeserializer.class.getName());
    
    // Manual commit for exactly-once processing with database
    props.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
    
    // Offset management
    props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");  // Process all messages
    
    // Session and heartbeat settings to prevent unnecessary rebalances
    props.put(ConsumerConfig.SESSION_TIMEOUT_MS_CONFIG, 30000);  // 30s session timeout
    props.put(ConsumerConfig.HEARTBEAT_INTERVAL_MS_CONFIG, 10000);  // 10s heartbeat
    props.put(ConsumerConfig.MAX_POLL_INTERVAL_MS_CONFIG, 300000);  // 5min max poll interval
    
    // Batch processing settings
    props.put(ConsumerConfig.MAX_POLL_RECORDS_CONFIG, 100);  // Reasonable batch size
    props.put(ConsumerConfig.FETCH_MIN_BYTES_CONFIG, 1024);  // 1KB minimum fetch
    props.put(ConsumerConfig.FETCH_MAX_WAIT_MS_CONFIG, 500);  // 500ms max wait
    
    return new KafkaConsumer<>(props);
  }
  
  /**
   * Create a consumer specifically for DLQ processing.
   * 
   * Uses different settings optimized for lower throughput, higher reliability.
   */
  public KafkaConsumer<String, byte[]> createDlqConsumer() {
    Properties props = new Properties();
    
    // Basic configuration
    props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
    props.put(ConsumerConfig.GROUP_ID_CONFIG, consumerGroup + "-dlq");
    props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
    props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, ByteArrayDeserializer.class.getName());
    
    // Manual commit for careful DLQ processing
    props.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
    
    // Conservative settings for DLQ
    props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
    props.put(ConsumerConfig.SESSION_TIMEOUT_MS_CONFIG, 60000);  // Longer timeout for DLQ
    props.put(ConsumerConfig.MAX_POLL_RECORDS_CONFIG, 10);  // Small batches for DLQ
    props.put(ConsumerConfig.MAX_POLL_INTERVAL_MS_CONFIG, 600000);  // 10min for DLQ processing
    
    return new KafkaConsumer<>(props);
  }
}