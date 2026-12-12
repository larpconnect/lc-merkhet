package org.larpconnect.merkhet.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;
import org.larpconnect.merkhet.test.ArchitectureRules;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

class DomainArchitectureTest {

  @Test
  void domainModuleSatisfiesArchitectureRules() {
    JavaClasses classes =
        new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("org.larpconnect.merkhet.domain");
    ArchitectureRules.checkLibraryModule("domain", classes);
  }

  @Test
  void domainConfigurationLoadsInSpringContext() {
    try (AnnotationConfigApplicationContext context =
        new AnnotationConfigApplicationContext(DomainConfiguration.class)) {
      assertThat(context.getBean(DomainConfiguration.class)).isNotNull();
    }
  }
}
