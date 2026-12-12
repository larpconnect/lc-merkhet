package org.larpconnect.merkhet.integration;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.net.URISyntaxException;
import java.nio.file.Path;
import java.security.CodeSource;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.TestTemplate;
import org.larpconnect.merkhet.test.ArchitectureRules;

class IntegrationArchitectureTest {

  private static final String BASE_PACKAGE = "org.larpconnect.merkhet";
  private static final String PARAMETERIZED_TEST = "org.junit.jupiter.params.ParameterizedTest";

  @Test
  void integrationClassesSatisfyModuleParityNullabilityAndFactoryIsolation() {
    JavaClasses integrationClasses = importIntegrationClasses();
    ArchitectureRules.packageCycleFree().check(integrationClasses);
    ArchitectureRules.packageToModuleParity("integration").check(integrationClasses);
    ArchitectureRules.packagesShouldBeNullMarked().check(integrationClasses);
    ArchitectureRules.pureFactoryIsolation().check(integrationClasses);
  }

  @Test
  void testcontainersRemainsIsolatedToIntegrationAcrossProductionAndIntegrationClasses() {
    JavaClasses productionClasses =
        createImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages(BASE_PACKAGE);
    JavaClasses integrationClasses = importIntegrationClasses();

    ArchitectureRules.noTestcontainersOutsideIntegration().check(productionClasses);
    ArchitectureRules.noTestcontainersOutsideIntegration().check(integrationClasses);
  }

  @Test
  void integrationContainsOnlyCucumberSuitesStepsAndArchitectureTests() {
    JavaClasses integrationClasses = importIntegrationClasses();
    methods()
        .that()
        .areDeclaredInClassesThat()
        .haveSimpleNameNotEndingWith("ArchitectureTest")
        .should()
        .notBeAnnotatedWith(Test.class)
        .andShould()
        .notBeAnnotatedWith(RepeatedTest.class)
        .andShould()
        .notBeAnnotatedWith(TestFactory.class)
        .andShould()
        .notBeAnnotatedWith(TestTemplate.class)
        .andShould()
        .notBeAnnotatedWith(PARAMETERIZED_TEST)
        .allowEmptyShould(true)
        .check(integrationClasses);
  }

  private static JavaClasses importIntegrationClasses() {
    return createImporter().importPath(integrationTestClassesDir());
  }

  private static Path integrationTestClassesDir() {
    CodeSource codeSource = IntegrationArchitectureTest.class.getProtectionDomain().getCodeSource();
    if (codeSource == null) {
      throw new IllegalStateException("Missing CodeSource for IntegrationArchitectureTest");
    }
    try {
      return Path.of(codeSource.getLocation().toURI());
    } catch (URISyntaxException ex) {
      throw new IllegalStateException("Invalid CodeSource URI for IntegrationArchitectureTest", ex);
    }
  }

  private static ClassFileImporter createImporter() {
    return new ClassFileImporter();
  }
}
