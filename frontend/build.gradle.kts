plugins {
  base
}

val pnpmExecutable =
    providers
        .systemProperty("os.name")
        .map { if (it.lowercase().contains("win")) "pnpm.cmd" else "pnpm" }
        .getOrElse("pnpm")

val frontendDir = layout.projectDirectory
val frontendWorkingDir = frontendDir.asFile
val openApiSpecFile = frontendDir.file("../api/src/main/resources/openapi/openapi.yaml")
val nonGeneratedSources =
    frontendDir.asFileTree.matching {
      include("src/**")
      exclude("src/generated/**")
    }

val pnpmInstall =
    tasks.register<Exec>("pnpmInstall") {
      group = "build"
      description = "Installs frontend dependencies via pnpm with a frozen lockfile."
      workingDir = frontendWorkingDir
      inputs.file(frontendDir.file("package.json")).withPathSensitivity(PathSensitivity.RELATIVE)
      inputs.file(frontendDir.file("pnpm-lock.yaml")).withPathSensitivity(PathSensitivity.RELATIVE)
      outputs.file(frontendDir.file("node_modules/.modules.yaml"))
      commandLine(pnpmExecutable, "install", "--frozen-lockfile")
    }

val pnpmGenerateApi =
    tasks.register<Exec>("pnpmGenerateApi") {
      group = "build"
      description = "Generates TypeScript OpenAPI types from the OpenAPI specification."
      dependsOn(pnpmInstall)
      workingDir = frontendWorkingDir
      inputs.file(openApiSpecFile).withPathSensitivity(PathSensitivity.RELATIVE)
      inputs.file(frontendDir.file("package.json")).withPathSensitivity(PathSensitivity.RELATIVE)
      inputs
          .file(frontendDir.file("node_modules/.modules.yaml"))
          .withPathSensitivity(PathSensitivity.RELATIVE)
      outputs.file(frontendDir.file("src/generated/api.d.ts"))
      commandLine(pnpmExecutable, "run", "generate:api")
    }

val pnpmLint =
    tasks.register<Exec>("pnpmLint") {
      group = "verification"
      description = "Runs frontend lint script via pnpm."
      dependsOn(pnpmGenerateApi)
      workingDir = frontendWorkingDir
      inputs.file(frontendDir.file("package.json")).withPathSensitivity(PathSensitivity.RELATIVE)
      inputs
          .file(frontendDir.file("eslint.config.js"))
          .withPathSensitivity(PathSensitivity.RELATIVE)
      inputs.file(frontendDir.file("tsconfig.json")).withPathSensitivity(PathSensitivity.RELATIVE)
      inputs.file(frontendDir.file("vite.config.ts")).withPathSensitivity(PathSensitivity.RELATIVE)
      inputs
          .file(frontendDir.file("node_modules/.modules.yaml"))
          .withPathSensitivity(PathSensitivity.RELATIVE)
      inputs
          .file(frontendDir.file("src/generated/api.d.ts"))
          .withPathSensitivity(PathSensitivity.RELATIVE)
      inputs.files(nonGeneratedSources).withPathSensitivity(PathSensitivity.RELATIVE)
      outputs.upToDateWhen { true }
      commandLine(pnpmExecutable, "run", "lint")
    }

val pnpmTypecheck =
    tasks.register<Exec>("pnpmTypecheck") {
      group = "verification"
      description = "Runs frontend typecheck script via pnpm."
      dependsOn(pnpmGenerateApi)
      workingDir = frontendWorkingDir
      inputs.file(frontendDir.file("package.json")).withPathSensitivity(PathSensitivity.RELATIVE)
      inputs.file(frontendDir.file("tsconfig.json")).withPathSensitivity(PathSensitivity.RELATIVE)
      inputs
          .file(frontendDir.file("node_modules/.modules.yaml"))
          .withPathSensitivity(PathSensitivity.RELATIVE)
      inputs
          .file(frontendDir.file("src/generated/api.d.ts"))
          .withPathSensitivity(PathSensitivity.RELATIVE)
      inputs.files(nonGeneratedSources).withPathSensitivity(PathSensitivity.RELATIVE)
      outputs.upToDateWhen { true }
      commandLine(pnpmExecutable, "run", "typecheck")
    }

val pnpmTest =
    tasks.register<Exec>("pnpmTest") {
      group = "verification"
      description = "Runs frontend unit test script via pnpm."
      dependsOn(pnpmGenerateApi)
      workingDir = frontendWorkingDir
      inputs.file(frontendDir.file("package.json")).withPathSensitivity(PathSensitivity.RELATIVE)
      inputs.file(frontendDir.file("tsconfig.json")).withPathSensitivity(PathSensitivity.RELATIVE)
      inputs.file(frontendDir.file("vite.config.ts")).withPathSensitivity(PathSensitivity.RELATIVE)
      inputs
          .file(frontendDir.file("node_modules/.modules.yaml"))
          .withPathSensitivity(PathSensitivity.RELATIVE)
      inputs
          .file(frontendDir.file("src/generated/api.d.ts"))
          .withPathSensitivity(PathSensitivity.RELATIVE)
      inputs.files(nonGeneratedSources).withPathSensitivity(PathSensitivity.RELATIVE)
      outputs.upToDateWhen { true }
      commandLine(pnpmExecutable, "run", "test")
    }

val pnpmBuild =
    tasks.register<Exec>("pnpmBuild") {
      group = "build"
      description = "Runs frontend production build script via pnpm."
      dependsOn(pnpmGenerateApi)
      workingDir = frontendWorkingDir
      inputs.file(frontendDir.file("package.json")).withPathSensitivity(PathSensitivity.RELATIVE)
      inputs.file(frontendDir.file("tsconfig.json")).withPathSensitivity(PathSensitivity.RELATIVE)
      inputs.file(frontendDir.file("vite.config.ts")).withPathSensitivity(PathSensitivity.RELATIVE)
      inputs.file(frontendDir.file("index.html")).withPathSensitivity(PathSensitivity.RELATIVE)
      inputs
          .file(frontendDir.file("node_modules/.modules.yaml"))
          .withPathSensitivity(PathSensitivity.RELATIVE)
      inputs
          .file(frontendDir.file("src/generated/api.d.ts"))
          .withPathSensitivity(PathSensitivity.RELATIVE)
      inputs.files(nonGeneratedSources).withPathSensitivity(PathSensitivity.RELATIVE)
      outputs.dir(frontendDir.dir("dist"))
      commandLine(pnpmExecutable, "run", "build")
    }

tasks.named("check") { dependsOn(pnpmLint, pnpmTypecheck, pnpmTest) }

tasks.named("build") { dependsOn(pnpmBuild) }
