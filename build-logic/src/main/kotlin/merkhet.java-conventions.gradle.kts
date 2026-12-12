import com.github.spotbugs.snom.Confidence
import com.github.spotbugs.snom.Effort
import com.github.spotbugs.snom.SpotBugsTask
import java.math.BigDecimal
import net.ltgt.gradle.errorprone.CheckSeverity
import net.ltgt.gradle.errorprone.errorprone
import net.ltgt.gradle.nullaway.nullaway
import org.larpconnect.merkhet.buildlogic.GeneratedClassExclusions

plugins {
    java
    checkstyle
    jacoco
    id("com.diffplug.spotless")
    id("net.ltgt.errorprone")
    id("net.ltgt.nullaway")
    id("com.github.spotbugs")
}

val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(25))
    }
}

dependencies {
    implementation(platform(project(":parent")))
    implementation(libs.findLibrary("jspecify").get())
    testImplementation(libs.findLibrary("junit-jupiter").get())
    testRuntimeOnly(libs.findLibrary("junit-platform-launcher").get())
    add("errorprone", libs.findLibrary("errorprone-core").get())
    add("errorprone", libs.findLibrary("nullaway").get())
}

spotless {
    java {
        target("src/**/*.java")
        targetExclude("build/generated/**")
        googleJavaFormat(libs.findVersion("googleJavaFormat").get().requiredVersion)
        shortenFullyQualifiedTypes()
        importOrder()
        removeUnusedImports()
    }
}

checkstyle {
    toolVersion = libs.findVersion("checkstyle").get().requiredVersion
    configFile = rootProject.layout.projectDirectory.file("config/checkstyle/checkstyle.xml").asFile
    maxWarnings = 0
    isIgnoreFailures = false
}

tasks.withType<Checkstyle>().configureEach {
    exclude { it.file.invariantSeparatorsPath.contains("/build/generated/") }
}

nullaway {
    annotatedPackages.add("org.larpconnect.merkhet")
}

tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.addAll(
        listOf(
            "-Xlint:all",
            "-Werror",
            "-Xlint:-processing",
            "-Xlint:-classfile",
            "-parameters",
        ),
    )
    options.errorprone {
        enabled.set(true)
        disableAllWarnings.set(false)
        disableWarningsInGeneratedCode.set(true)
        excludedPaths.set(".*/build/generated/.*")
        error(
            "AddNullMarkedToPackageInfo",
            "ParameterMissingNullable",
            "RedundantNullCheck",
            "FieldMissingNullable",
            "ReturnMissingNullable",
        )
        nullaway {
            severity.set(CheckSeverity.ERROR)
            jspecifyMode.set(true)
        }
    }
}

val generatedDir = layout.buildDirectory.dir("generated")
val mainClassesDirs = sourceSets.named("main").map { it.output.classesDirs }
val testClassesDirs = sourceSets.named("test").map { it.output.classesDirs }

fun filteredClassesTree(
    classesDirs: Provider<FileCollection>,
    genDir: Provider<Directory>,
): Provider<FileTree> =
    classesDirs.map { dirs ->
        dirs.asFileTree.matching {
            exclude("**/generated/**", "**/package-info.class")
            exclude { element ->
                GeneratedClassExclusions.isGeneratedClass(
                    element.relativePath.pathString,
                    genDir.get().asFile,
                )
            }
        }
    }

val filteredMainClasses = filteredClassesTree(mainClassesDirs, generatedDir)
val filteredTestClasses = filteredClassesTree(testClassesDirs, generatedDir)

spotbugs {
    toolVersion.set(libs.findVersion("spotbugs").get().requiredVersion)
    ignoreFailures.set(false)
    effort.set(Effort.MAX)
    reportLevel.set(Confidence.DEFAULT)
    excludeFilter.set(rootProject.layout.projectDirectory.file("config/spotbugs/exclude.xml"))
}

tasks.withType<SpotBugsTask>().configureEach {
    reports.create("xml") {
        required.set(true)
    }
    reports.create("html") {
        required.set(true)
    }
}

tasks.named<SpotBugsTask>("spotbugsMain") {
    classes = files(filteredMainClasses)
}

tasks.named<SpotBugsTask>("spotbugsTest") {
    classes = files(filteredTestClasses)
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    finalizedBy(tasks.named("jacocoTestReport"))
}

jacoco {
    toolVersion = libs.findVersion("jacoco").get().requiredVersion
}

val jacocoMainClasses =
    filteredMainClasses.map { tree ->
        tree.matching { exclude("**/org/larpconnect/merkhet/app/MerkhetApplication*") }
    }

tasks.named<JacocoReport>("jacocoTestReport") {
    dependsOn(tasks.withType<Test>())
    classDirectories.setFrom(jacocoMainClasses)
    reports {
        xml.required.set(true)
        html.required.set(true)
    }
}

tasks.named<JacocoCoverageVerification>("jacocoTestCoverageVerification") {
    dependsOn(tasks.withType<Test>(), tasks.named("jacocoTestReport"))
    classDirectories.setFrom(jacocoMainClasses)
    violationRules {
        rule {
            element = "BUNDLE"
            limit {
                counter = "LINE"
                value = "COVEREDRATIO"
                minimum = BigDecimal("0.85")
            }
            limit {
                counter = "BRANCH"
                value = "COVEREDRATIO"
                minimum = BigDecimal("0.90")
            }
        }
    }
}

tasks.named("check") {
    dependsOn(tasks.named("jacocoTestCoverageVerification"))
}
