import net.ltgt.gradle.errorprone.errorprone
import org.gradle.api.artifacts.type.ArtifactTypeDefinition
import org.openapitools.generator.gradle.plugin.tasks.GenerateTask
import org.openapitools.generator.gradle.plugin.tasks.ValidateTask

plugins {
    id("merkhet.java-library")
    alias(libs.plugins.openapiGenerator)
}

dependencies {
    api(project(":common"))
    api(libs.spring.context)
    api(libs.spring.boot.starter.webmvc)
    api(libs.jakarta.validation.api)
    testImplementation(project(":test"))
    testImplementation(libs.assertj.core)
}

val openApiSpecPath = layout.projectDirectory.file("src/main/resources/openapi/openapi.yaml").asFile.path
val openApiOutputDir = layout.buildDirectory.dir("generated/sources/openapi")
val generatedJavaDir = layout.buildDirectory.dir("generated/sources/openapi/src/main/java")

tasks.named<ValidateTask>("openApiValidate") {
    inputSpec.set(openApiSpecPath)
}

val openApiGenerateTask =
    tasks.named<GenerateTask>("openApiGenerate") {
        generatorName.set("spring")
        inputSpec.set(openApiSpecPath)
        outputDir.set(openApiOutputDir)
        apiPackage.set("org.larpconnect.merkhet.api.generated.api")
        modelPackage.set("org.larpconnect.merkhet.api.generated.model")
        invokerPackage.set("org.larpconnect.merkhet.api.generated.invoker")
        configOptions.set(
            mapOf(
                "useSpringBoot4" to "true",
                "useJackson3" to "true",
                "useJakartaEe" to "true",
                "interfaceOnly" to "true",
                "skipDefaultInterface" to "true",
                "useTags" to "true",
                "dateLibrary" to "java8",
                "annotationLibrary" to "none",
                "documentationProvider" to "none",
                "openApiNullable" to "false",
                "useBeanValidation" to "true",
                "useRecords" to "true",
            ),
        )
    }

val generated =
    sourceSets.create("generated") {
        java.srcDir(openApiGenerateTask.map { generatedJavaDir.get().asFile })
        compileClasspath += configurations.named("compileClasspath").get()
        runtimeClasspath += configurations.named("runtimeClasspath").get()
    }

val compileGeneratedJavaTask =
    tasks.named<JavaCompile>("compileGeneratedJava") {
        options.compilerArgs.removeAll { it == "-Werror" || it.startsWith("-Xlint:") }
        if (!options.compilerArgs.contains("-parameters")) {
            options.compilerArgs.add("-parameters")
        }
        options.errorprone.enabled.set(false)
    }

tasks.named("checkstyleGenerated") { enabled = false }
tasks.named("spotbugsGenerated") { enabled = false }

sourceSets.main {
    output.dir(mapOf("builtBy" to compileGeneratedJavaTask), generated.java.classesDirectory)
    compileClasspath += generated.output
}

configurations.named("apiElements") {
    outgoing.variants.named("classes") {
        artifact(generated.java.classesDirectory) {
            type = ArtifactTypeDefinition.JVM_CLASS_DIRECTORY
            builtBy(compileGeneratedJavaTask)
        }
    }
}

tasks.named("check") {
    dependsOn(tasks.named("openApiValidate"))
}
