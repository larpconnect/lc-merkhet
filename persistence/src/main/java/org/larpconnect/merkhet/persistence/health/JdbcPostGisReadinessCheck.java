package org.larpconnect.merkhet.persistence.health;

import org.larpconnect.merkhet.domain.health.PostGisReadinessCheck;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;

/** JDBC-backed {@link PostGisReadinessCheck} querying {@code pg_extension} for PostGIS. */
public final class JdbcPostGisReadinessCheck implements PostGisReadinessCheck {

  private static final Logger logger = LoggerFactory.getLogger(JdbcPostGisReadinessCheck.class);
  private static final String POSTGIS_QUERY =
      "SELECT extversion FROM pg_extension WHERE extname = 'postgis'";

  private final JdbcClient jdbcClient;

  /**
   * Creates a readiness check backed by the given {@link JdbcClient}.
   *
   * @param jdbcClient Spring JDBC client used to query extension metadata
   */
  public JdbcPostGisReadinessCheck(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public boolean isPostGisInstalled() {
    try {
      return jdbcClient
          .sql(POSTGIS_QUERY)
          .query(String.class)
          .optional()
          .filter(version -> !version.isBlank())
          .isPresent();
    } catch (DataAccessException ex) {
      logger.warn("PostGIS readiness check failed ({})", ex.getClass().getSimpleName());
      return false;
    }
  }
}
