package org.larpconnect.merkhet.app.health;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.larpconnect.merkhet.domain.health.PostGisReadinessCheck;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;

@ExtendWith(MockitoExtension.class)
class PostGisHealthIndicatorTest {

  @Mock private PostGisReadinessCheck postGisReadinessCheck;

  @Test
  void returnsUpWhenPostGisIsInstalled() {
    when(postGisReadinessCheck.isPostGisInstalled()).thenReturn(true);
    PostGisHealthIndicator indicator = new PostGisHealthIndicator(postGisReadinessCheck);

    Health health = indicator.health();

    assertThat(health.getStatus()).isEqualTo(Status.UP);
  }

  @Test
  void returnsDownWhenPostGisIsNotInstalled() {
    when(postGisReadinessCheck.isPostGisInstalled()).thenReturn(false);
    PostGisHealthIndicator indicator = new PostGisHealthIndicator(postGisReadinessCheck);

    Health health = indicator.health();

    assertThat(health.getStatus()).isEqualTo(Status.DOWN);
  }
}
