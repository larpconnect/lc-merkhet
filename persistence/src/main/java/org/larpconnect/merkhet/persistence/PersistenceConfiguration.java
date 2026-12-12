package org.larpconnect.merkhet.persistence;

import org.larpconnect.merkhet.domain.health.DatabaseHealthCheck;
import org.larpconnect.merkhet.domain.health.PostGisReadinessCheck;
import org.larpconnect.merkhet.persistence.health.JdbcDatabaseHealthCheck;
import org.larpconnect.merkhet.persistence.health.JdbcPostGisReadinessCheck;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Explicit Spring {@link Configuration} for the {@code :persistence} module. */
@Configuration(proxyBeanMethods = false)
public class PersistenceConfiguration {

  /**
   * Exports the JDBC-backed {@link DatabaseHealthCheck} port adapter.
   *
   * @param jdbcClient Spring JDBC client
   * @return configured {@link DatabaseHealthCheck}
   */
  @Bean
  public DatabaseHealthCheck databaseHealthCheck(JdbcClient jdbcClient) {
    return new JdbcDatabaseHealthCheck(jdbcClient);
  }

  /**
   * Exports the JDBC-backed {@link PostGisReadinessCheck} port adapter.
   *
   * @param jdbcClient Spring JDBC client
   * @return configured {@link PostGisReadinessCheck}
   */
  @Bean
  public PostGisReadinessCheck postGisReadinessCheck(JdbcClient jdbcClient) {
    return new JdbcPostGisReadinessCheck(jdbcClient);
  }
}
