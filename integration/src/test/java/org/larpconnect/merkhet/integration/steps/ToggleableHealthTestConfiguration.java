package org.larpconnect.merkhet.integration.steps;

import java.util.concurrent.atomic.AtomicBoolean;
import org.larpconnect.merkhet.domain.health.DatabaseHealthCheck;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Test configuration exposing a toggleable {@link DatabaseHealthCheck} wrapper bean. */
@TestConfiguration(proxyBeanMethods = false)
public class ToggleableHealthTestConfiguration {

  private static final AtomicBoolean HEALTHY = new AtomicBoolean(true);

  /**
   * Sets whether the wrapped database health check passes through to the real JDBC check.
   *
   * @param healthy {@code true} for normal pass-through, {@code false} to simulate failure
   */
  public static void setHealthy(boolean healthy) {
    HEALTHY.set(healthy);
  }

  /**
   * Wraps the production {@code databaseHealthCheck} bean as {@code @Primary} so scenarios can
   * simulate transient database failures safely.
   *
   * @param delegate real JDBC database health check bean
   * @return toggleable {@link DatabaseHealthCheck} wrapper
   */
  @Bean
  @Primary
  public DatabaseHealthCheck toggleableDatabaseHealthCheck(
      @Qualifier("databaseHealthCheck") DatabaseHealthCheck delegate) {
    return () -> HEALTHY.get() && delegate.isHealthy();
  }
}
