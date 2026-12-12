package org.larpconnect.merkhet.app.health;

import java.time.OffsetDateTime;
import org.larpconnect.merkhet.api.generated.model.HealthResponse;

/** Pure factory for building contract-backed {@link HealthResponse} instances. */
public class HealthResponseFactory {

  /**
   * Builds a {@link HealthResponse} for LarpSync with the given status and UTC server timestamp.
   *
   * @param status health status enum value
   * @param serverTime pre-resolved UTC timestamp
   * @return contract {@link HealthResponse}
   */
  public HealthResponse create(HealthResponse.StatusEnum status, OffsetDateTime serverTime) {
    return new HealthResponse(HealthResponse.ServiceEnum.LARP_SYNC, status, serverTime);
  }
}
