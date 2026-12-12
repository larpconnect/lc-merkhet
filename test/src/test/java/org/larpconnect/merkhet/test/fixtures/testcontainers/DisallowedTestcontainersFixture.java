package org.larpconnect.merkhet.test.fixtures.testcontainers;

import org.testcontainers.postgresql.PostgreSQLContainer;

public final class DisallowedTestcontainersFixture {

  private DisallowedTestcontainersFixture() {}

  public static PostgreSQLContainer create() {
    return new PostgreSQLContainer();
  }
}
