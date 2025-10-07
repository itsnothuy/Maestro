package dev.actorflow.it;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Assertions;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
class WiringIT {

  @Container static final PostgreSQLContainer<?> pg = new PostgreSQLContainer<>("postgres:16-alpine");
  @Container static final KafkaContainer kafka = new KafkaContainer("apache/kafka-native:3.8.0");

  @Test void containersStart() {
    Assertions.assertTrue(pg.isRunning());
    Assertions.assertTrue(kafka.isRunning());
  }
}
