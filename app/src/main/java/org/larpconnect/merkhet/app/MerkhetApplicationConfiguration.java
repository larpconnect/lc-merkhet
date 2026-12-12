package org.larpconnect.merkhet.app;

import java.time.Clock;
import org.larpconnect.merkhet.api.ApiConfiguration;
import org.larpconnect.merkhet.app.health.HealthResponseFactory;
import org.larpconnect.merkhet.app.health.PostGisHealthIndicator;
import org.larpconnect.merkhet.app.logging.CorrelationIdFilter;
import org.larpconnect.merkhet.common.CommonConfiguration;
import org.larpconnect.merkhet.domain.DomainConfiguration;
import org.larpconnect.merkhet.domain.health.PostGisReadinessCheck;
import org.larpconnect.merkhet.messaging.MessagingConfiguration;
import org.larpconnect.merkhet.persistence.PersistenceConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/** Explicit Spring {@link Configuration} Module Composition Root for Merkhet. */
@Configuration(proxyBeanMethods = false)
@Import({
  ApiConfiguration.class,
  CommonConfiguration.class,
  DomainConfiguration.class,
  MessagingConfiguration.class,
  PersistenceConfiguration.class
})
public class MerkhetApplicationConfiguration {

  /**
   * Provides the system UTC clock used for API timestamps.
   *
   * @return UTC {@link Clock}
   */
  @Bean
  public Clock systemClock() {
    return Clock.systemUTC();
  }

  /**
   * Provides the pure factory for contract {@code HealthResponse} payloads.
   *
   * @return {@link HealthResponseFactory}
   */
  @Bean
  public HealthResponseFactory healthResponseFactory() {
    return new HealthResponseFactory();
  }

  /**
   * Provides the Actuator PostGIS readiness indicator registered under id {@code postgis}.
   *
   * @param postGisReadinessCheck domain PostGIS readiness check
   * @return {@link PostGisHealthIndicator}
   */
  @Bean("postgisHealthIndicator")
  public PostGisHealthIndicator postgisHealthIndicator(
      PostGisReadinessCheck postGisReadinessCheck) {
    return new PostGisHealthIndicator(postGisReadinessCheck);
  }

  /**
   * Provides the servlet correlation ID filter binding {@code X-Request-Id} into MDC.
   *
   * @return {@link CorrelationIdFilter}
   */
  @Bean
  public CorrelationIdFilter correlationIdFilter() {
    return new CorrelationIdFilter();
  }
}
