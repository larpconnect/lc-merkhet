package org.larpconnect.merkhet.app.health;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.larpconnect.merkhet.api.generated.api.HealthApi;
import org.larpconnect.merkhet.api.generated.model.HealthResponse;
import org.larpconnect.merkhet.domain.health.DatabaseHealthCheck;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

/** Public REST controller implementing the contract-first {@link HealthApi} endpoint. */
@RestController
public class HealthController implements HealthApi {

  private final DatabaseHealthCheck databaseHealthCheck;
  private final HealthResponseFactory healthResponseFactory;
  private final Clock clock;

  /**
   * Creates a {@link HealthController} wired with domain health port, factory, and clock.
   *
   * @param databaseHealthCheck database availability check
   * @param healthResponseFactory response DTO factory
   * @param clock UTC clock source
   */
  public HealthController(
      DatabaseHealthCheck databaseHealthCheck,
      HealthResponseFactory healthResponseFactory,
      Clock clock) {
    this.databaseHealthCheck = databaseHealthCheck;
    this.healthResponseFactory = healthResponseFactory;
    this.clock = clock;
  }

  @Override
  public ResponseEntity<HealthResponse> getSystemHealth() {
    boolean healthy = databaseHealthCheck.isHealthy();
    OffsetDateTime serverTime = OffsetDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
    HealthResponse.StatusEnum status =
        healthy ? HealthResponse.StatusEnum.OK : HealthResponse.StatusEnum.DEGRADED;
    HealthResponse body = healthResponseFactory.create(status, serverTime);
    return healthy
        ? ResponseEntity.ok(body)
        : ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(body);
  }
}
