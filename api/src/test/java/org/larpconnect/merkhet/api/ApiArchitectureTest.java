package org.larpconnect.merkhet.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;
import org.larpconnect.merkhet.test.ArchitectureRules;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

class ApiArchitectureTest {

  @Test
  void apiModuleSatisfiesArchitectureRules() {
    JavaClasses classes =
        new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("org.larpconnect.merkhet.api");
    ArchitectureRules.checkLibraryModule("api", classes);
  }

  @Test
  void apiConfigurationLoadsInSpringContext() {
    try (AnnotationConfigApplicationContext context =
        new AnnotationConfigApplicationContext(ApiConfiguration.class)) {
      assertThat(context.getBean(ApiConfiguration.class)).isNotNull();
    }
  }
}
