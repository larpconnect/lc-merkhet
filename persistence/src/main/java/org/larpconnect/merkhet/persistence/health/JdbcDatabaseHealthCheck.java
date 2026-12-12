package org.larpconnect.merkhet.persistence.health;

import org.larpconnect.merkhet.domain.health.DatabaseHealthCheck;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;

/** JDBC-backed {@link DatabaseHealthCheck} probing primary database connectivity. */
public final class JdbcDatabaseHealthCheck implements DatabaseHealthCheck {

  private static final Logger logger = LoggerFactory.getLogger(JdbcDatabaseHealthCheck.class);
  private static final String HEALTH_QUERY = "SELECT 1";

  private final JdbcClient jdbcClient;

  /**
   * Creates a health check backed by the given {@link JdbcClient}.
   *
   * @param jdbcClient Spring JDBC client used to probe the database
   */
  public JdbcDatabaseHealthCheck(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public boolean isHealthy() {
    try {
      return jdbcClient
          .sql(HEALTH_QUERY)
          .query(Integer.class)
          .optional()
          .map(value -> value == 1)
          .orElse(false);
    } catch (DataAccessException ex) {
      logger.warn("Database health check failed ({})", ex.getClass().getSimpleName());
      return false;
    }
  }
}
