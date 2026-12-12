package org.larpconnect.merkhet.domain.health;

/** Pure-Java domain port for probing primary database availability. */
@FunctionalInterface
public interface DatabaseHealthCheck {

  /**
   * Checks whether the primary database connection is healthy.
   *
   * @return {@code true} when the database responds as healthy; {@code false} otherwise
   */
  boolean isHealthy();
}
