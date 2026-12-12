package org.larpconnect.merkhet.messaging;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;
import org.larpconnect.merkhet.test.ArchitectureRules;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

class MessagingArchitectureTest {

  @Test
  void messagingModuleSatisfiesArchitectureRules() {
    JavaClasses classes =
        new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("org.larpconnect.merkhet.messaging");
    ArchitectureRules.checkLibraryModule("messaging", classes);
  }

  @Test
  void messagingConfigurationLoadsInSpringContext() {
    try (AnnotationConfigApplicationContext context =
        new AnnotationConfigApplicationContext(MessagingConfiguration.class)) {
      assertThat(context.getBean(MessagingConfiguration.class)).isNotNull();
    }
  }
}
