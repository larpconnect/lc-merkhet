package org.larpconnect.merkhet.test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaAnnotation;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaConstructorCall;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaMethodCall;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.CompositeArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.ComponentScans;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/** Reusable ArchUnit architectural and isolation rules for Merkhet modules. */
public final class ArchitectureRules {

  private static final String BASE_PACKAGE = "org.larpconnect.merkhet";
  private static final String TEST_PACKAGE_PATTERN = "org.larpconnect.merkhet.test..";
  private static final String APP_PACKAGE_PATTERN = "org.larpconnect.merkhet.app..";
  private static final String INTEGRATION_PACKAGE_PATTERN = "org.larpconnect.merkhet.integration..";
  private static final String TESTCONTAINERS_PACKAGE_PATTERN = "org.testcontainers..";
  private static final String SPRING_BOOT_APPLICATION =
      "org.springframework.boot.autoconfigure.SpringBootApplication";

  private ArchitectureRules() {}

  /** Checks that both module-level slices and subpackage slices are cycle-free. */
  public static ArchRule packageCycleFree() {
    ArchRule moduleSlices =
        slices()
            .matching("org.larpconnect.merkhet.(*)..")
            .should()
            .beFreeOfCycles()
            .allowEmptyShould(true);
    ArchRule subpackageSlices =
        slices()
            .matching("org.larpconnect.merkhet.(**)")
            .should()
            .beFreeOfCycles()
            .allowEmptyShould(true);
    return CompositeArchRule.of(moduleSlices).and(subpackageSlices);
  }

  /** Checks that all non-synthetic classes reside under {@code org.larpconnect.merkhet.<mod>..}. */
  public static ArchRule packageToModuleParity(String moduleName) {
    if (moduleName.isBlank()) {
      throw new IllegalArgumentException("moduleName must not be blank");
    }
    return classes()
        .that(notSynthetic())
        .should()
        .resideInAPackage(BASE_PACKAGE + "." + moduleName + "..");
  }

  /** Checks that every handwritten production package is annotated with {@link NullMarked}. */
  public static ArchRule packagesShouldBeNullMarked() {
    return classes()
        .that(notSynthetic().and(notGenerated()))
        .should(
            new ArchCondition<>("reside in a @NullMarked package") {
              @Override
              public void check(JavaClass item, ConditionEvents events) {
                boolean marked = item.getPackage().isAnnotatedWith(NullMarked.class);
                String message =
                    item.getName() + " package " + item.getPackageName() + " lacks @NullMarked";
                events.add(new SimpleConditionEvent(item, marked, message));
              }
            })
        .allowEmptyShould(true);
  }

  /**
   * Checks that at most one public {@link Configuration} class exists in a library module.
   *
   * @param moduleName library module name (not {@code "app"})
   */
  public static ArchRule atMostOnePublicConfigurationPerLibraryModule(String moduleName) {
    if (moduleName.isBlank()) {
      throw new IllegalArgumentException("moduleName must not be blank");
    }
    if ("app".equals(moduleName)) {
      return classes()
          .that(DescribedPredicate.alwaysFalse())
          .should(ArchCondition.from(DescribedPredicate.alwaysTrue()))
          .allowEmptyShould(true);
    }
    return classes()
        .that()
        .resideInAPackage(BASE_PACKAGE + "." + moduleName + "..")
        .and()
        .haveModifier(JavaModifier.PUBLIC)
        .and()
        .areAnnotatedWith(Configuration.class)
        .should(atMostOneClassCondition(moduleName))
        .allowEmptyShould(true);
  }

  /**
   * Forbids {@link Configuration} classes outside {@code :app} from using {@link Import} on classes
   * belonging to a different Merkhet top-level module.
   */
  public static ArchRule noCrossModuleConfigurationImportsInLibraryModules() {
    return classes()
        .that()
        .areAnnotatedWith(Configuration.class)
        .and()
        .resideOutsideOfPackage(APP_PACKAGE_PATTERN)
        .and()
        .areAnnotatedWith(Import.class)
        .should(noCrossModuleImportCondition())
        .allowEmptyShould(true);
  }

  /**
   * Forbids {@link ComponentScan}, {@link ComponentScans}, and unnarrowed {@code
   * SpringBootApplication} scanning.
   */
  public static ArchRule noBroadComponentScanning() {
    ArchRule noComponentScan =
        classes()
            .that(notSynthetic())
            .should()
            .notBeAnnotatedWith(ComponentScan.class)
            .andShould()
            .notBeAnnotatedWith(ComponentScans.class)
            .allowEmptyShould(true);
    ArchRule narrowedSpringBootApp =
        classes()
            .that()
            .areAnnotatedWith(SPRING_BOOT_APPLICATION)
            .should(narrowedSpringBootApplicationCondition())
            .allowEmptyShould(true);
    return CompositeArchRule.of(noComponentScan).and(narrowedSpringBootApp);
  }

  /**
   * Conservative Pure Factory Isolation guard: non-exempt methods that instantiate non-JDK,
   * non-exception types must not invoke unrelated collaborator methods.
   */
  public static ArchRule pureFactoryIsolation() {
    return methods()
        .that(nonExemptFactoryCheckMethod())
        .should(pureFactoryCondition())
        .allowEmptyShould(true);
  }

  /**
   * Forbids classes outside {@code :integration} from depending on {@code org.testcontainers..}.
   */
  public static ArchRule noTestcontainersOutsideIntegration() {
    return noClasses()
        .that(notSynthetic())
        .and()
        .resideOutsideOfPackage(INTEGRATION_PACKAGE_PATTERN)
        .and()
        .resideOutsideOfPackage(TESTCONTAINERS_PACKAGE_PATTERN)
        .should()
        .dependOnClassesThat()
        .resideInAPackage(TESTCONTAINERS_PACKAGE_PATTERN)
        .allowEmptyShould(true);
  }

  /** Runs all structural and isolation rules for a single library module. */
  public static void checkLibraryModule(String moduleName, JavaClasses classes) {
    if (moduleName.isBlank() || "app".equals(moduleName)) {
      throw new IllegalArgumentException(
          "moduleName must be a non-blank library module name (not 'app')");
    }
    packageCycleFree().check(classes);
    packageToModuleParity(moduleName).check(classes);
    packagesShouldBeNullMarked().check(classes);
    atMostOnePublicConfigurationPerLibraryModule(moduleName).check(classes);
    noCrossModuleConfigurationImportsInLibraryModules().check(classes);
    noBroadComponentScanning().check(classes);
    pureFactoryIsolation().check(classes);
    noTestcontainersOutsideIntegration().check(classes);
  }

  /**
   * Runs application-wide composition rules across all production modules while excluding {@code
   * org.larpconnect.merkhet.test..} helpers from production checks.
   */
  public static void checkApplicationComposition(JavaClasses classes) {
    JavaClasses productionClasses =
        classes.that(
            DescribedPredicate.not(JavaClass.Predicates.resideInAPackage(TEST_PACKAGE_PATTERN)));
    packageCycleFree().check(productionClasses);
    allProductionClassesInModulePackages().check(productionClasses);
    packagesShouldBeNullMarked().check(productionClasses);
    noCrossModuleConfigurationImportsInLibraryModules().check(productionClasses);
    noBroadComponentScanning().check(productionClasses);
    pureFactoryIsolation().check(productionClasses);
    noTestcontainersOutsideIntegration().check(productionClasses);
  }

  private static ArchRule allProductionClassesInModulePackages() {
    return classes()
        .that(notSynthetic())
        .should(
            new ArchCondition<>("reside inside a module package under " + BASE_PACKAGE) {
              @Override
              public void check(JavaClass item, ConditionEvents events) {
                boolean valid = extractTopLevelModule(item.getPackageName()) != null;
                events.add(
                    new SimpleConditionEvent(
                        item,
                        valid,
                        item.getName() + " must reside under " + BASE_PACKAGE + ".<module>.."));
              }
            });
  }

  private static ArchCondition<JavaClass> atMostOneClassCondition(String moduleName) {
    return new ArchCondition<>("contain at most one public @Configuration class") {
      private final List<JavaClass> matched = new ArrayList<>();

      @Override
      public void init(Collection<JavaClass> allObjectsToTest) {
        matched.clear();
      }

      @Override
      public void check(JavaClass item, ConditionEvents events) {
        matched.add(item);
      }

      @Override
      public void finish(ConditionEvents events) {
        if (matched.size() > 1) {
          String names = matched.stream().map(JavaClass::getName).toList().toString();
          events.add(
              SimpleConditionEvent.violated(
                  matched.get(0),
                  "Module :"
                      + moduleName
                      + " has multiple public @Configuration classes: "
                      + names));
        }
      }
    };
  }

  private static ArchCondition<JavaClass> noCrossModuleImportCondition() {
    return new ArchCondition<>("not @Import classes from another Merkhet module") {
      @Override
      public void check(JavaClass item, ConditionEvents events) {
        String sourceModule = extractTopLevelModule(item.getPackageName());
        JavaClass[] targets =
            classArrayProperty(item.getAnnotationOfType(Import.class.getName()), "value");
        if (sourceModule == null || targets.length == 0) {
          events.add(
              SimpleConditionEvent.satisfied(item, item.getName() + " has no cross @Import"));
          return;
        }
        checkImportedTargets(item, sourceModule, targets, events);
      }
    };
  }

  private static void checkImportedTargets(
      JavaClass item, String sourceModule, JavaClass[] targets, ConditionEvents events) {
    for (JavaClass target : targets) {
      String targetModule = extractTopLevelModule(target.getPackageName());
      if (targetModule != null && !targetModule.equals(sourceModule)) {
        events.add(
            SimpleConditionEvent.violated(
                item,
                item.getName()
                    + " (module :"
                    + sourceModule
                    + ") must not @Import "
                    + target.getName()
                    + " (module :"
                    + targetModule
                    + ")"));
        return;
      }
    }
    events.add(SimpleConditionEvent.satisfied(item, item.getName() + " @Import is same-module"));
  }

  private static ArchCondition<JavaClass> narrowedSpringBootApplicationCondition() {
    return new ArchCondition<>(
        "narrow @SpringBootApplication via scanBasePackageClasses without scanBasePackages") {
      @Override
      public void check(JavaClass item, ConditionEvents events) {
        JavaAnnotation<JavaClass> annotation = item.getAnnotationOfType(SPRING_BOOT_APPLICATION);
        if (hasNonEmptyScanBasePackages(annotation)) {
          events.add(
              SimpleConditionEvent.violated(
                  item, item.getName() + " must not declare non-empty scanBasePackages"));
          return;
        }
        checkScanBasePackageClasses(item, annotation, events);
      }
    };
  }

  private static boolean hasNonEmptyScanBasePackages(JavaAnnotation<JavaClass> annotation) {
    return stringArrayProperty(annotation, "scanBasePackages").length > 0;
  }

  private static void checkScanBasePackageClasses(
      JavaClass item, JavaAnnotation<JavaClass> annotation, ConditionEvents events) {
    JavaClass[] targets = classArrayProperty(annotation, "scanBasePackageClasses");
    if (targets.length == 0) {
      events.add(
          SimpleConditionEvent.violated(
              item,
              item.getName() + " must specify scanBasePackageClasses narrowed to its module"));
      return;
    }
    String modulePkg = modulePackagePrefix(item.getPackageName());
    for (JavaClass target : targets) {
      if (!isInPackageOrSubpackage(target.getPackageName(), modulePkg)) {
        events.add(
            SimpleConditionEvent.violated(
                item,
                item.getName()
                    + " scanBasePackageClasses target "
                    + target.getName()
                    + " escapes module package "
                    + modulePkg));
        return;
      }
    }
    events.add(
        SimpleConditionEvent.satisfied(item, item.getName() + " narrows scanBasePackageClasses"));
  }

  private static String[] stringArrayProperty(JavaAnnotation<JavaClass> annotation, String name) {
    return annotation
        .get(name)
        .filter(String[].class::isInstance)
        .map(String[].class::cast)
        .orElse(new String[0]);
  }

  private static JavaClass[] classArrayProperty(JavaAnnotation<JavaClass> annotation, String name) {
    return annotation
        .get(name)
        .filter(JavaClass[].class::isInstance)
        .map(JavaClass[].class::cast)
        .orElse(new JavaClass[0]);
  }

  private static DescribedPredicate<JavaMethod> nonExemptFactoryCheckMethod() {
    return new DescribedPredicate<>("non-exempt production method") {
      @Override
      public boolean test(JavaMethod method) {
        JavaClass owner = method.getOwner();
        return !method.getModifiers().contains(JavaModifier.SYNTHETIC)
            && !owner.isRecord()
            && !owner.getSimpleName().endsWith("Builder")
            && !isGeneratedClass(owner);
      }
    };
  }

  private static ArchCondition<JavaMethod> pureFactoryCondition() {
    return new ArchCondition<>("not mix non-exempt object instantiation with collaborator calls") {
      @Override
      public void check(JavaMethod method, ConditionEvents events) {
        Set<JavaClass> constructedTypes = collectConstructedTypes(method);
        if (constructedTypes.isEmpty()) {
          events.add(
              SimpleConditionEvent.satisfied(
                  method, method.getFullName() + " constructs no tracked types"));
          return;
        }
        checkCallsInFactoryMethod(method, constructedTypes, events);
      }
    };
  }

  private static Set<JavaClass> collectConstructedTypes(JavaMethod method) {
    Set<JavaClass> constructedTypes = new HashSet<>();
    for (JavaConstructorCall call : method.getConstructorCallsFromSelf()) {
      JavaClass target = call.getTargetOwner();
      if (!isExemptConstructedType(target)) {
        constructedTypes.add(target);
      }
    }
    return constructedTypes;
  }

  private static void checkCallsInFactoryMethod(
      JavaMethod method, Set<JavaClass> constructedTypes, ConditionEvents events) {
    for (JavaMethodCall call : method.getMethodCallsFromSelf()) {
      JavaClass targetOwner = call.getTargetOwner();
      if (!isAllowedCallTarget(targetOwner, constructedTypes)) {
        events.add(
            SimpleConditionEvent.violated(
                method,
                method.getFullName()
                    + " mixes object construction with collaborator call "
                    + call.getTarget().getFullName()));
        return;
      }
    }
    events.add(SimpleConditionEvent.satisfied(method, method.getFullName() + " is a pure factory"));
  }

  private static boolean isExemptConstructedType(JavaClass target) {
    return isJdkLangOrUtil(target) || target.isAssignableTo(Throwable.class);
  }

  private static boolean isAllowedCallTarget(
      JavaClass targetOwner, Set<JavaClass> constructedTypes) {
    if (isJdkLangOrUtil(targetOwner)) {
      return true;
    }
    for (JavaClass constructed : constructedTypes) {
      if (constructed.isAssignableTo(targetOwner.getName())) {
        return true;
      }
    }
    return false;
  }

  private static boolean isJdkLangOrUtil(JavaClass javaClass) {
    String pkg = javaClass.getPackageName();
    return isInPackageOrSubpackage(pkg, "java.lang") || isInPackageOrSubpackage(pkg, "java.util");
  }

  private static DescribedPredicate<JavaClass> notSynthetic() {
    return new DescribedPredicate<>("not synthetic") {
      @Override
      public boolean test(JavaClass javaClass) {
        return !javaClass.getModifiers().contains(JavaModifier.SYNTHETIC);
      }
    };
  }

  private static DescribedPredicate<JavaClass> notGenerated() {
    return new DescribedPredicate<>("not generated") {
      @Override
      public boolean test(JavaClass javaClass) {
        return !isGeneratedClass(javaClass);
      }
    };
  }

  private static boolean isGeneratedClass(JavaClass javaClass) {
    String pkg = javaClass.getPackageName();
    if (pkg.endsWith(".generated") || pkg.contains(".generated.")) {
      return true;
    }
    return javaClass
        .getSource()
        .map(source -> source.getUri().toString().contains("/build/generated/"))
        .orElse(false);
  }

  private static @Nullable String extractTopLevelModule(String packageName) {
    if (!packageName.startsWith(BASE_PACKAGE + ".")) {
      return null;
    }
    String remainder = packageName.substring(BASE_PACKAGE.length() + 1);
    int dotIndex = remainder.indexOf('.');
    return dotIndex < 0 ? remainder : remainder.substring(0, dotIndex);
  }

  private static String modulePackagePrefix(String packageName) {
    String module = extractTopLevelModule(packageName);
    return module == null ? packageName : BASE_PACKAGE + "." + module;
  }

  private static boolean isInPackageOrSubpackage(String packageName, String prefix) {
    return packageName.equals(prefix) || packageName.startsWith(prefix + ".");
  }
}
