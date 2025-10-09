package dev.actorflow.core;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;

class RetryPolicyTest {
  
  @Test
  @DisplayName("Default policy should have reasonable defaults")
  void testDefaultPolicy() {
    RetryPolicy policy = RetryPolicy.defaultPolicy();
    
    assertEquals(5, policy.getMaxAttempts());
    assertTrue(policy.shouldRetry(1));
    assertTrue(policy.shouldRetry(5));
    assertFalse(policy.shouldRetry(6));
  }
  
  @Test
  @DisplayName("Exponential backoff should increase delay with each attempt")
  void testExponentialBackoff() {
    RetryPolicy policy = new RetryPolicy(5, Duration.ofSeconds(1), Duration.ofMinutes(10), 0.0); // No jitter
    
    Duration delay1 = policy.calculateDelay(1);
    Duration delay2 = policy.calculateDelay(2);
    Duration delay3 = policy.calculateDelay(3);
    
    assertEquals(Duration.ofSeconds(1), delay1);
    assertEquals(Duration.ofSeconds(2), delay2);
    assertEquals(Duration.ofSeconds(4), delay3);
  }
  
  @Test
  @DisplayName("Max delay should cap exponential growth")
  void testMaxDelayCap() {
    RetryPolicy policy = new RetryPolicy(10, Duration.ofSeconds(1), Duration.ofSeconds(5), 0.0);
    
    Duration delay10 = policy.calculateDelay(10);
    
    assertEquals(Duration.ofSeconds(5), delay10); // Should be capped at maxDelay
  }
  
  @Test
  @DisplayName("Jitter should add randomness to delay")
  void testJitter() {
    RetryPolicy policy = new RetryPolicy(3, Duration.ofSeconds(1), Duration.ofMinutes(1), 0.2); // 20% jitter
    
    Duration delay1a = policy.calculateDelay(1);
    Duration delay1b = policy.calculateDelay(1);
    
    // With jitter, delays should vary (though they might occasionally be equal)
    // Test multiple times to reduce flakiness
    boolean foundVariation = false;
    for (int i = 0; i < 10; i++) {
      Duration delayA = policy.calculateDelay(2);
      Duration delayB = policy.calculateDelay(2);
      if (!delayA.equals(delayB)) {
        foundVariation = true;
        break;
      }
    }
    
    assertTrue(foundVariation, "Jitter should cause variation in delays");
  }
  
  @Test
  @DisplayName("Should not retry beyond max attempts")
  void testMaxAttempts() {
    RetryPolicy policy = new RetryPolicy(3, Duration.ofSeconds(1), Duration.ofMinutes(1), 0.0);
    
    assertTrue(policy.shouldRetry(1));
    assertTrue(policy.shouldRetry(2));
    assertTrue(policy.shouldRetry(3));
    assertFalse(policy.shouldRetry(4));
    
    assertEquals(Duration.ZERO, policy.calculateDelay(4));
  }
  
  @Test
  @DisplayName("Development policy should be faster for quick iteration")
  void testDevelopmentPolicy() {
    RetryPolicy devPolicy = RetryPolicy.developmentPolicy();
    RetryPolicy defaultPolicy = RetryPolicy.defaultPolicy();
    
    assertTrue(devPolicy.getMaxAttempts() <= defaultPolicy.getMaxAttempts());
    assertTrue(devPolicy.calculateDelay(1).compareTo(defaultPolicy.calculateDelay(1)) <= 0);
  }
  
  @Test
  @DisplayName("Constructor should validate parameters")
  void testParameterValidation() {
    assertThrows(IllegalArgumentException.class, () -> 
        new RetryPolicy(0, Duration.ofSeconds(1), Duration.ofMinutes(1), 0.1)
    );
    
    assertThrows(IllegalArgumentException.class, () -> 
        new RetryPolicy(5, Duration.ofSeconds(-1), Duration.ofMinutes(1), 0.1)
    );
    
    assertThrows(IllegalArgumentException.class, () -> 
        new RetryPolicy(5, Duration.ofMinutes(5), Duration.ofSeconds(1), 0.1)
    );
    
    assertThrows(IllegalArgumentException.class, () -> 
        new RetryPolicy(5, Duration.ofSeconds(1), Duration.ofMinutes(1), -0.1)
    );
    
    assertThrows(IllegalArgumentException.class, () -> 
        new RetryPolicy(5, Duration.ofSeconds(1), Duration.ofMinutes(1), 1.1)
    );
  }
}