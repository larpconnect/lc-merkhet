package org.larpconnect.merkhet.app.health;

import org.larpconnect.merkhet.domain.health.PostGisReadinessCheck;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;

/** Actuator {@link HealthIndicator} reporting PostGIS extension readiness. */
public final class PostGisHealthIndicator implements HealthIndicator {

  private final PostGisReadinessCheck postGisReadinessCheck;

  /**
   * Creates a {@link PostGisHealthIndicator} backed by the domain readiness check.
   *
   * @param postGisReadinessCheck PostGIS readiness domain port
   */
  public PostGisHealthIndicator(PostGisReadinessCheck postGisReadinessCheck) {
    this.postGisReadinessCheck = postGisReadinessCheck;
  }

  @Override
  public Health health() {
    return postGisReadinessCheck.isPostGisInstalled() ? Health.up().build() : Health.down().build();
  }
}
