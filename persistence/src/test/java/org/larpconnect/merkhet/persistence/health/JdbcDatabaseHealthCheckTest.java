package org.larpconnect.merkhet.persistence.health;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;

class JdbcDatabaseHealthCheckTest {

  @Test
  void returnsTrueWhenQueryReturnsOne() {
    JdbcClient jdbcClient = mockQueryResult(Optional.of(1));
    JdbcDatabaseHealthCheck check = new JdbcDatabaseHealthCheck(jdbcClient);

    assertThat(check.isHealthy()).isTrue();
  }

  @Test
  void returnsFalseWhenQueryReturnsNonOne() {
    JdbcClient jdbcClient = mockQueryResult(Optional.of(2));
    JdbcDatabaseHealthCheck check = new JdbcDatabaseHealthCheck(jdbcClient);

    assertThat(check.isHealthy()).isFalse();
  }

  @Test
  void returnsFalseWhenQueryReturnsEmpty() {
    JdbcClient jdbcClient = mockQueryResult(Optional.empty());
    JdbcDatabaseHealthCheck check = new JdbcDatabaseHealthCheck(jdbcClient);

    assertThat(check.isHealthy()).isFalse();
  }

  @Test
  void returnsFalseWhenDataAccessExceptionThrown() {
    JdbcClient jdbcClient = mock(JdbcClient.class);
    when(jdbcClient.sql("SELECT 1"))
        .thenThrow(new DataAccessResourceFailureException("connection refused"));
    JdbcDatabaseHealthCheck check = new JdbcDatabaseHealthCheck(jdbcClient);

    assertThat(check.isHealthy()).isFalse();
  }

  @SuppressWarnings("unchecked")
  private static JdbcClient mockQueryResult(Optional<Integer> result) {
    JdbcClient jdbcClient = mock(JdbcClient.class);
    JdbcClient.StatementSpec statementSpec = mock(JdbcClient.StatementSpec.class);
    JdbcClient.MappedQuerySpec<Integer> querySpec = mock(JdbcClient.MappedQuerySpec.class);
    when(jdbcClient.sql("SELECT 1")).thenReturn(statementSpec);
    when(statementSpec.query(Integer.class)).thenReturn(querySpec);
    when(querySpec.optional()).thenReturn(result);
    return jdbcClient;
  }
}
