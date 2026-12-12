package org.larpconnect.merkhet.integration;

import org.testcontainers.postgresql.PostgreSQLContainer;

public final class AllowedIntegrationTestcontainersFixture {

  private AllowedIntegrationTestcontainersFixture() {}

  public static PostgreSQLContainer create() {
    return new PostgreSQLContainer();
  }
}
