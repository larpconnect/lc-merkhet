package org.larpconnect.merkhet.domain.health;

/** Pure-Java domain port for verifying PostGIS extension readiness. */
@FunctionalInterface
public interface PostGisReadinessCheck {

  /**
   * Checks whether the PostGIS extension is installed and available.
   *
   * @return {@code true} when PostGIS is installed; {@code false} otherwise
   */
  boolean isPostGisInstalled();
}
