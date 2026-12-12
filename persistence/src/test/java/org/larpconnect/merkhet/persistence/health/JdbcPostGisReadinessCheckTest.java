package org.larpconnect.merkhet.persistence.health;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;

class JdbcPostGisReadinessCheckTest {

  private static final String POSTGIS_QUERY =
      "SELECT extversion FROM pg_extension WHERE extname = 'postgis'";

  @Test
  void returnsTrueWhenPostGisVersionIsPresent() {
    JdbcClient jdbcClient = mockQueryResult(Optional.of("3.6.0"));
    JdbcPostGisReadinessCheck check = new JdbcPostGisReadinessCheck(jdbcClient);

    assertThat(check.isPostGisInstalled()).isTrue();
  }

  @Test
  void returnsFalseWhenPostGisVersionIsBlank() {
    JdbcClient jdbcClient = mockQueryResult(Optional.of("   "));
    JdbcPostGisReadinessCheck check = new JdbcPostGisReadinessCheck(jdbcClient);

    assertThat(check.isPostGisInstalled()).isFalse();
  }

  @Test
  void returnsFalseWhenPostGisExtensionIsMissing() {
    JdbcClient jdbcClient = mockQueryResult(Optional.empty());
    JdbcPostGisReadinessCheck check = new JdbcPostGisReadinessCheck(jdbcClient);

    assertThat(check.isPostGisInstalled()).isFalse();
  }

  @Test
  void returnsFalseWhenDataAccessExceptionThrown() {
    JdbcClient jdbcClient = mock(JdbcClient.class);
    when(jdbcClient.sql(POSTGIS_QUERY))
        .thenThrow(new DataAccessResourceFailureException("connection refused"));
    JdbcPostGisReadinessCheck check = new JdbcPostGisReadinessCheck(jdbcClient);

    assertThat(check.isPostGisInstalled()).isFalse();
  }

  @SuppressWarnings("unchecked")
  private static JdbcClient mockQueryResult(Optional<String> result) {
    JdbcClient jdbcClient = mock(JdbcClient.class);
    JdbcClient.StatementSpec statementSpec = mock(JdbcClient.StatementSpec.class);
    JdbcClient.MappedQuerySpec<String> querySpec = mock(JdbcClient.MappedQuerySpec.class);
    when(jdbcClient.sql(POSTGIS_QUERY)).thenReturn(statementSpec);
    when(statementSpec.query(String.class)).thenReturn(querySpec);
    when(querySpec.optional()).thenReturn(result);
    return jdbcClient;
  }
}
