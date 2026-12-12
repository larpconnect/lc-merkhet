package org.larpconnect.merkhet.test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;
import org.larpconnect.merkhet.RootPackageFixture;
import org.larpconnect.merkhet.app.TestAppConfiguration;
import org.larpconnect.merkhet.common.CommonConfiguration;
import org.larpconnect.merkhet.integration.AllowedIntegrationTestcontainersFixture;
import org.larpconnect.merkhet.test.fixtures.crossimport.CrossModuleImportConfiguration;
import org.larpconnect.merkhet.test.fixtures.factory.AbstractProduct;
import org.larpconnect.merkhet.test.fixtures.factory.Collaborator;
import org.larpconnect.merkhet.test.fixtures.factory.CreatedProduct;
import org.larpconnect.merkhet.test.fixtures.factory.GenericFactory;
import org.larpconnect.merkhet.test.fixtures.factory.MixedFactoryFixture;
import org.larpconnect.merkhet.test.fixtures.factory.PureFactoryFixture;
import org.larpconnect.merkhet.test.fixtures.factory.RecordFactoryFixture;
import org.larpconnect.merkhet.test.fixtures.factory.SampleBuilder;
import org.larpconnect.merkhet.test.fixtures.sameimport.HelperConfiguration;
import org.larpconnect.merkhet.test.fixtures.sameimport.SameModuleImportConfiguration;
import org.larpconnect.merkhet.test.fixtures.scanning.BasePackagesSpringBootAppFixture;
import org.larpconnect.merkhet.test.fixtures.scanning.ComponentScanFixture;
import org.larpconnect.merkhet.test.fixtures.scanning.ComponentScansFixture;
import org.larpconnect.merkhet.test.fixtures.scanning.DefaultSpringBootAppFixture;
import org.larpconnect.merkhet.test.fixtures.scanning.EscapingSpringBootAppFixture;
import org.larpconnect.merkhet.test.fixtures.scanning.ValidSpringBootAppFixture;
import org.larpconnect.merkhet.test.fixtures.testcontainers.DisallowedTestcontainersFixture;
import org.larpconnect.merkhet.test.fixtures.valid.ValidModuleService;
import org.testcontainers.postgresql.PostgreSQLContainer;

class ArchitectureRulesTest {

  private static final ClassFileImporter IMPORTER = new ClassFileImporter();

  @Test
  void packageCycleFreePassesForAcyclicPackages() {
    JavaClasses classes = IMPORTER.importPackages("org.larpconnect.merkhet.test.fixtures.acyclic");
    assertThatCode(() -> ArchitectureRules.packageCycleFree().check(classes))
        .doesNotThrowAnyException();
  }

  @Test
  void packageCycleFreeFailsForCyclicPackages() {
    JavaClasses classes = IMPORTER.importPackages("org.larpconnect.merkhet.test.fixtures.cycle");
    assertThatThrownBy(() -> ArchitectureRules.packageCycleFree().check(classes))
        .isInstanceOf(AssertionError.class);
  }

  @Test
  void packageToModuleParityPassesAndFailsAppropriately() {
    JavaClasses classes = IMPORTER.importPackages("org.larpconnect.merkhet.test.fixtures.valid");
    assertThatCode(() -> ArchitectureRules.packageToModuleParity("test").check(classes))
        .doesNotThrowAnyException();
    assertThatThrownBy(() -> ArchitectureRules.packageToModuleParity("domain").check(classes))
        .isInstanceOf(AssertionError.class);
    assertThatThrownBy(() -> ArchitectureRules.packageToModuleParity("  "))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void packagesShouldBeNullMarkedEnforcesPackageAnnotation() {
    JavaClasses marked = IMPORTER.importPackages("org.larpconnect.merkhet.test.fixtures.valid");
    assertThatCode(() -> ArchitectureRules.packagesShouldBeNullMarked().check(marked))
        .doesNotThrowAnyException();

    JavaClasses unmarked =
        IMPORTER.importPackages("org.larpconnect.merkhet.test.fixtures.unmarked");
    assertThatThrownBy(() -> ArchitectureRules.packagesShouldBeNullMarked().check(unmarked))
        .isInstanceOf(AssertionError.class);

    JavaClasses generated =
        IMPORTER.importPackages("org.larpconnect.merkhet.test.fixtures.generated");
    assertThatCode(() -> ArchitectureRules.packagesShouldBeNullMarked().check(generated))
        .doesNotThrowAnyException();
  }

  @Test
  void atMostOnePublicConfigurationAllowsZeroOrOneAndRejectsMultiple() {
    JavaClasses none = IMPORTER.importPackages("org.larpconnect.merkhet.test.fixtures.noconfig");
    assertThatCode(() ->
            ArchitectureRules.atMostOnePublicConfigurationPerLibraryModule("test").check(none))
        .doesNotThrowAnyException();

    JavaClasses single =
        IMPORTER.importPackages("org.larpconnect.merkhet.test.fixtures.singleconfig");
    assertThatCode(() ->
            ArchitectureRules.atMostOnePublicConfigurationPerLibraryModule("test").check(single))
        .doesNotThrowAnyException();

    JavaClasses multiple =
        IMPORTER.importPackages("org.larpconnect.merkhet.test.fixtures.multiconfig");
    assertThatThrownBy(() ->
            ArchitectureRules.atMostOnePublicConfigurationPerLibraryModule("test").check(multiple))
        .isInstanceOf(AssertionError.class);

    assertThatCode(() ->
            ArchitectureRules.atMostOnePublicConfigurationPerLibraryModule("app").check(multiple))
        .doesNotThrowAnyException();

    assertThatThrownBy(() -> ArchitectureRules.atMostOnePublicConfigurationPerLibraryModule(""))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void crossModuleConfigurationImportsRejectedOutsideApp() {
    JavaClasses sameModule =
        IMPORTER.importClasses(
            SameModuleImportConfiguration.class,
            HelperConfiguration.class,
            ValidModuleService.class);
    assertThatCode(() ->
            ArchitectureRules.noCrossModuleConfigurationImportsInLibraryModules().check(sameModule))
        .doesNotThrowAnyException();

    JavaClasses appRoot =
        IMPORTER.importClasses(TestAppConfiguration.class, CommonConfiguration.class);
    assertThatCode(() ->
            ArchitectureRules.noCrossModuleConfigurationImportsInLibraryModules().check(appRoot))
        .doesNotThrowAnyException();

    JavaClasses crossModule =
        IMPORTER.importClasses(CrossModuleImportConfiguration.class, CommonConfiguration.class);
    assertThatThrownBy(() ->
            ArchitectureRules.noCrossModuleConfigurationImportsInLibraryModules()
                .check(crossModule))
        .isInstanceOf(AssertionError.class);
  }

  @Test
  void noBroadComponentScanningRejectsComponentScanAndUnnarrowedSpringBootApp() {
    JavaClasses valid =
        IMPORTER.importClasses(ValidSpringBootAppFixture.class, ValidModuleService.class);
    assertThatCode(() -> ArchitectureRules.noBroadComponentScanning().check(valid))
        .doesNotThrowAnyException();

    assertThatThrownBy(() ->
            ArchitectureRules.noBroadComponentScanning()
                .check(IMPORTER.importClasses(ComponentScanFixture.class)))
        .isInstanceOf(AssertionError.class);

    assertThatThrownBy(() ->
            ArchitectureRules.noBroadComponentScanning()
                .check(IMPORTER.importClasses(ComponentScansFixture.class)))
        .isInstanceOf(AssertionError.class);

    assertThatThrownBy(() ->
            ArchitectureRules.noBroadComponentScanning()
                .check(IMPORTER.importClasses(DefaultSpringBootAppFixture.class)))
        .isInstanceOf(AssertionError.class);

    assertThatThrownBy(() ->
            ArchitectureRules.noBroadComponentScanning()
                .check(IMPORTER.importClasses(BasePackagesSpringBootAppFixture.class)))
        .isInstanceOf(AssertionError.class);

    assertThatThrownBy(() ->
            ArchitectureRules.noBroadComponentScanning()
                .check(
                    IMPORTER.importClasses(
                        EscapingSpringBootAppFixture.class, CommonConfiguration.class)))
        .isInstanceOf(AssertionError.class);
  }

  @Test
  void pureFactoryIsolationAllowsPureFactoriesAndExemptionsAndRejectsMixedMethods() {
    JavaClasses passing =
        IMPORTER.importClasses(
            PureFactoryFixture.class,
            GenericFactory.class,
            RecordFactoryFixture.class,
            SampleBuilder.class,
            AbstractProduct.class,
            CreatedProduct.class,
            Collaborator.class);
    assertThatCode(() -> ArchitectureRules.pureFactoryIsolation().check(passing))
        .doesNotThrowAnyException();

    JavaClasses generated =
        IMPORTER.importPackages("org.larpconnect.merkhet.test.fixtures.generated");
    assertThatCode(() -> ArchitectureRules.pureFactoryIsolation().check(generated))
        .doesNotThrowAnyException();

    JavaClasses failing =
        IMPORTER.importClasses(
            MixedFactoryFixture.class,
            AbstractProduct.class,
            CreatedProduct.class,
            Collaborator.class);
    assertThatThrownBy(() -> ArchitectureRules.pureFactoryIsolation().check(failing))
        .isInstanceOf(AssertionError.class);
  }

  @Test
  void checkLibraryModuleAndCheckApplicationCompositionEnforceExpectedScopes() {
    JavaClasses commonClasses =
        new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("org.larpconnect.merkhet.common");
    assertThatCode(() -> ArchitectureRules.checkLibraryModule("common", commonClasses))
        .doesNotThrowAnyException();

    assertThatThrownBy(() -> ArchitectureRules.checkLibraryModule("app", commonClasses))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> ArchitectureRules.checkLibraryModule(" ", commonClasses))
        .isInstanceOf(IllegalArgumentException.class);

    JavaClasses appAndTestHelper =
        IMPORTER.importPackages(
            "org.larpconnect.merkhet.common",
            "org.larpconnect.merkhet.app",
            "org.larpconnect.merkhet.test");
    assertThatCode(() -> ArchitectureRules.checkApplicationComposition(appAndTestHelper))
        .doesNotThrowAnyException();

    JavaClasses withRootPackageClass = IMPORTER.importClasses(RootPackageFixture.class);
    assertThatThrownBy(() -> ArchitectureRules.checkApplicationComposition(withRootPackageClass))
        .isInstanceOf(AssertionError.class)
        .hasMessageContaining("must reside under org.larpconnect.merkhet.<module>");
  }

  @Test
  void noTestcontainersOutsideIntegrationAllowsIntegrationAndRejectsOtherModules() {
    JavaClasses valid = IMPORTER.importClasses(ValidModuleService.class);
    assertThatCode(() -> ArchitectureRules.noTestcontainersOutsideIntegration().check(valid))
        .doesNotThrowAnyException();

    JavaClasses integrationAllowed =
        IMPORTER.importClasses(
            AllowedIntegrationTestcontainersFixture.class, PostgreSQLContainer.class);
    assertThatCode(
            () -> ArchitectureRules.noTestcontainersOutsideIntegration().check(integrationAllowed))
        .doesNotThrowAnyException();

    JavaClasses disallowed =
        IMPORTER.importClasses(DisallowedTestcontainersFixture.class, PostgreSQLContainer.class);
    assertThatThrownBy(
            () -> ArchitectureRules.noTestcontainersOutsideIntegration().check(disallowed))
        .isInstanceOf(AssertionError.class);

    JavaClasses testCredentials =
        new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("org.larpconnect.merkhet.test")
            .that(
                new DescribedPredicate<>("production class excluding ArchitectureRules") {
                  @Override
                  public boolean test(JavaClass javaClass) {
                    return !javaClass.getName().startsWith(ArchitectureRules.class.getName());
                  }
                });
    assertThatCode(() -> ArchitectureRules.checkLibraryModule("test", testCredentials))
        .doesNotThrowAnyException();
  }
}
