package org.larpconnect.merkhet.common;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;
import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

@AnalyzeClasses(
    packages = "org.larpconnect.merkhet.common",
    importOptions = ImportOption.Predefined.DoNotIncludeTests.class)
class CommonArchitectureTest {

  @ArchTest
  static final ArchRule MODULE_SLICES_FREE_OF_CYCLES =
      slices().matching("org.larpconnect.merkhet.(*)..").should().beFreeOfCycles();

  @ArchTest
  static final ArchRule SUBPACKAGE_SLICES_FREE_OF_CYCLES =
      slices().matching("org.larpconnect.merkhet.(**)").should().beFreeOfCycles();

  @ArchTest
  static final ArchRule PACKAGE_TO_MODULE_PARITY =
      classes().should().resideInAPackage("org.larpconnect.merkhet.common..");

  @ArchTest
  static final ArchRule PACKAGES_SHOULD_BE_NULL_MARKED =
      classes()
          .that()
          .doNotHaveModifier(JavaModifier.SYNTHETIC)
          .should(
              new ArchCondition<>("reside in a @NullMarked package") {
                @Override
                public void check(JavaClass item, ConditionEvents events) {
                  boolean marked = item.getPackage().isAnnotatedWith(NullMarked.class);
                  events.add(
                      new SimpleConditionEvent(
                          item,
                          marked,
                          item.getName() + " package " + item.getPackageName() + " @NullMarked"));
                }
              });

  @ArchTest
  static final ArchRule NO_CROSS_MODULE_IMPORTS_OR_COMPONENT_SCAN =
      classes()
          .that()
          .areAnnotatedWith(Configuration.class)
          .should()
          .notBeAnnotatedWith(Import.class)
          .andShould()
          .notBeAnnotatedWith(ComponentScan.class);

  @ArchTest
  static void singleCommonConfiguration(JavaClasses classes) {
    List<JavaClass> configs = new ArrayList<>();
    for (JavaClass javaClass : classes) {
      if (javaClass.isAnnotatedWith(Configuration.class)
          && javaClass.getModifiers().contains(JavaModifier.PUBLIC)) {
        configs.add(javaClass);
      }
    }
    assertThat(configs).hasSize(1);
    assertThat(configs.get(0).getFullName()).isEqualTo(CommonConfiguration.class.getName());
  }

  @Test
  void commonConfigurationLoadsInSpringContext() {
    try (AnnotationConfigApplicationContext context =
        new AnnotationConfigApplicationContext(CommonConfiguration.class)) {
      assertThat(context.getBean(CommonConfiguration.class)).isNotNull();
    }
  }
}
