package org.larpconnect.merkhet.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;
import org.larpconnect.merkhet.domain.health.DatabaseHealthCheck;
import org.larpconnect.merkhet.domain.health.PostGisReadinessCheck;
import org.larpconnect.merkhet.persistence.health.JdbcDatabaseHealthCheck;
import org.larpconnect.merkhet.persistence.health.JdbcPostGisReadinessCheck;
import org.larpconnect.merkhet.test.ArchitectureRules;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.jdbc.core.simple.JdbcClient;

class PersistenceArchitectureTest {

  @Test
  void persistenceModuleSatisfiesArchitectureRules() {
    JavaClasses classes =
        new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("org.larpconnect.merkhet.persistence");
    ArchitectureRules.checkLibraryModule("persistence", classes);
  }

  @Test
  void persistenceConfigurationLoadsInSpringContext() {
    try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
      context.register(PersistenceConfiguration.class);
      context.registerBean(JdbcClient.class, () -> mock(JdbcClient.class));
      context.refresh();
      assertThat(context.getBean(PersistenceConfiguration.class)).isNotNull();
      assertThat(context.getBean(DatabaseHealthCheck.class))
          .isInstanceOf(JdbcDatabaseHealthCheck.class);
      assertThat(context.getBean(PostGisReadinessCheck.class))
          .isInstanceOf(JdbcPostGisReadinessCheck.class);
    }
  }
}
