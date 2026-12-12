package org.larpconnect.merkhet.app.health;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.larpconnect.merkhet.api.generated.model.HealthResponse;

class HealthResponseFactoryTest {

  private final HealthResponseFactory factory = new HealthResponseFactory();

  @Test
  void createsOkResponseWithLarpSyncServiceAndUtcTimestamp() {
    OffsetDateTime now = OffsetDateTime.of(2026, 12, 11, 7, 30, 0, 0, ZoneOffset.UTC);

    HealthResponse response = factory.create(HealthResponse.StatusEnum.OK, now);

    assertThat(response.service()).isEqualTo(HealthResponse.ServiceEnum.LARP_SYNC);
    assertThat(response.status()).isEqualTo(HealthResponse.StatusEnum.OK);
    assertThat(response.serverTime()).isEqualTo(now);
  }

  @Test
  void createsDegradedResponseWithLarpSyncServiceAndUtcTimestamp() {
    OffsetDateTime now = OffsetDateTime.of(2026, 12, 11, 7, 31, 0, 0, ZoneOffset.UTC);

    HealthResponse response = factory.create(HealthResponse.StatusEnum.DEGRADED, now);

    assertThat(response.service()).isEqualTo(HealthResponse.ServiceEnum.LARP_SYNC);
    assertThat(response.status()).isEqualTo(HealthResponse.StatusEnum.DEGRADED);
    assertThat(response.serverTime()).isEqualTo(now);
  }
}
