package dev.actorflow.core;

import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Configurable retry policy with exponential backoff and jitter.
 * 
 * Implements standard SRE practices for resilient message processing.
 */
public class RetryPolicy {
  
  private final int maxAttempts;
  private final Duration baseDelay;
  private final Duration maxDelay;
  private final double jitterFactor;
  
  public RetryPolicy(int maxAttempts, Duration baseDelay, Duration maxDelay, double jitterFactor) {
    if (maxAttempts <= 0) throw new IllegalArgumentException("maxAttempts must be positive");
    if (baseDelay.isNegative()) throw new IllegalArgumentException("baseDelay cannot be negative");
    if (maxDelay.compareTo(baseDelay) < 0) throw new IllegalArgumentException("maxDelay must be >= baseDelay");
    if (jitterFactor < 0 || jitterFactor > 1) throw new IllegalArgumentException("jitterFactor must be between 0 and 1");
    
    this.maxAttempts = maxAttempts;
    this.baseDelay = baseDelay;
    this.maxDelay = maxDelay;
    this.jitterFactor = jitterFactor;
  }
  
  /**
   * Calculate delay for given attempt number with exponential backoff and jitter.
   * 
   * @param attempt Current attempt number (1-based)
   * @return Delay duration, or empty if max attempts exceeded
   */
  public Duration calculateDelay(int attempt) {
    if (attempt > maxAttempts) {
      return Duration.ZERO; // No more retries
    }
    
    // Exponential backoff: delay = baseDelay * (2^(attempt-1))
    long baseDelayMs = baseDelay.toMillis();
    long exponentialDelayMs = baseDelayMs * (1L << Math.min(attempt - 1, 20)); // Cap to prevent overflow
    
    // Apply max delay cap
    long cappedDelayMs = Math.min(exponentialDelayMs, maxDelay.toMillis());
    
    // Add jitter: ±jitterFactor% random variation
    if (jitterFactor > 0) {
      double jitterRange = cappedDelayMs * jitterFactor;
      double jitter = (ThreadLocalRandom.current().nextDouble() - 0.5) * 2 * jitterRange;
      cappedDelayMs = Math.max(0, cappedDelayMs + (long) jitter);
    }
    
    return Duration.ofMillis(cappedDelayMs);
  }
  
  /**
   * Check if retry should be attempted for given attempt number.
   */
  public boolean shouldRetry(int attempt) {
    return attempt <= maxAttempts;
  }
  
  public int getMaxAttempts() {
    return maxAttempts;
  }
  
  /**
   * Default retry policy: 5 attempts, 1s base delay, 5min max delay, 10% jitter.
   */
  public static RetryPolicy defaultPolicy() {
    return new RetryPolicy(5, Duration.ofSeconds(1), Duration.ofMinutes(5), 0.1);
  }
  
  /**
   * Aggressive retry policy for development: 3 attempts, 100ms base delay, 30s max delay.
   */
  public static RetryPolicy developmentPolicy() {
    return new RetryPolicy(3, Duration.ofMillis(100), Duration.ofSeconds(30), 0.1);
  }
}