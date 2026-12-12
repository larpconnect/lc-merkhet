package org.larpconnect.merkhet.app.health;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.larpconnect.merkhet.api.generated.model.HealthResponse;
import org.larpconnect.merkhet.domain.health.DatabaseHealthCheck;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

@ExtendWith(MockitoExtension.class)
class HealthControllerTest {

  private static final Instant FIXED_INSTANT = Instant.parse("2026-12-11T07:45:00Z");

  @Mock private DatabaseHealthCheck databaseHealthCheck;

  @Test
  void returnsHttp200OkWhenDatabaseIsHealthy() {
    when(databaseHealthCheck.isHealthy()).thenReturn(true);
    HealthController controller =
        new HealthController(
            databaseHealthCheck,
            new HealthResponseFactory(),
            Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC));

    ResponseEntity<HealthResponse> response = controller.getSystemHealth();

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody())
        .isEqualTo(
            new HealthResponse(
                HealthResponse.ServiceEnum.LARP_SYNC,
                HealthResponse.StatusEnum.OK,
                OffsetDateTime.ofInstant(FIXED_INSTANT, ZoneOffset.UTC)));
  }

  @Test
  void returnsHttp503DegradedWhenDatabaseIsUnhealthy() {
    when(databaseHealthCheck.isHealthy()).thenReturn(false);
    HealthController controller =
        new HealthController(
            databaseHealthCheck,
            new HealthResponseFactory(),
            Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC));

    ResponseEntity<HealthResponse> response = controller.getSystemHealth();

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    assertThat(response.getBody())
        .isEqualTo(
            new HealthResponse(
                HealthResponse.ServiceEnum.LARP_SYNC,
                HealthResponse.StatusEnum.DEGRADED,
                OffsetDateTime.ofInstant(FIXED_INSTANT, ZoneOffset.UTC)));
  }

  @Test
  void normalizesNonUtcClockToUtcOffset() {
    when(databaseHealthCheck.isHealthy()).thenReturn(true);
    HealthController controller =
        new HealthController(
            databaseHealthCheck,
            new HealthResponseFactory(),
            Clock.fixed(FIXED_INSTANT, ZoneId.of("America/Los_Angeles")));

    ResponseEntity<HealthResponse> response = controller.getSystemHealth();

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    HealthResponse body = Objects.requireNonNull(response.getBody());
    assertThat(body.serverTime().getOffset()).isEqualTo(ZoneOffset.UTC);
    assertThat(body.serverTime().toInstant()).isEqualTo(FIXED_INSTANT);
  }
}
