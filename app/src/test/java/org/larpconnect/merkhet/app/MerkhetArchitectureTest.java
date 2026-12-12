package org.larpconnect.merkhet.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.time.Clock;
import org.junit.jupiter.api.Test;
import org.larpconnect.merkhet.api.ApiConfiguration;
import org.larpconnect.merkhet.app.health.HealthResponseFactory;
import org.larpconnect.merkhet.app.health.PostGisHealthIndicator;
import org.larpconnect.merkhet.app.logging.CorrelationIdFilter;
import org.larpconnect.merkhet.common.CommonConfiguration;
import org.larpconnect.merkhet.domain.DomainConfiguration;
import org.larpconnect.merkhet.messaging.MessagingConfiguration;
import org.larpconnect.merkhet.persistence.PersistenceConfiguration;
import org.larpconnect.merkhet.test.ArchitectureRules;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.jdbc.core.simple.JdbcClient;

class MerkhetArchitectureTest {

  @Test
  void applicationCompositionSatisfiesArchitectureRules() {
    JavaClasses classes =
        new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("org.larpconnect.merkhet");
    ArchitectureRules.checkApplicationComposition(classes);
  }

  @Test
  void applicationConfigurationLoadsAllModuleConfigurationsInSpringContext() {
    try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
      context.register(MerkhetApplicationConfiguration.class);
      context.registerBean(JdbcClient.class, () -> mock(JdbcClient.class));
      context.refresh();

      assertThat(context.getBean(MerkhetApplicationConfiguration.class)).isNotNull();
      assertThat(context.getBean(ApiConfiguration.class)).isNotNull();
      assertThat(context.getBean(CommonConfiguration.class)).isNotNull();
      assertThat(context.getBean(DomainConfiguration.class)).isNotNull();
      assertThat(context.getBean(MessagingConfiguration.class)).isNotNull();
      assertThat(context.getBean(PersistenceConfiguration.class)).isNotNull();
      assertThat(context.getBean(Clock.class)).isNotNull();
      assertThat(context.getBean(HealthResponseFactory.class)).isNotNull();
      assertThat(context.getBean("postgisHealthIndicator", PostGisHealthIndicator.class))
          .isNotNull();
      assertThat(context.getBean(CorrelationIdFilter.class)).isNotNull();
    }
  }
}
