import org.jetbrains.intellij.platform.gradle.TestFrameworkType

plugins {
    java
    alias(libs.plugins.intellij.platform)
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

repositories {
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

dependencies {
    implementation(project(":core"))

    intellijPlatform {
        intellijIdea(providers.gradleProperty("platformVersion"))
        testFramework(TestFrameworkType.Platform)
    }

    testImplementation(libs.junit4)
    testImplementation(libs.opentest4j)
}

intellijPlatform {
    // Names the distribution ZIP (ConfigTrace-<version>.zip) and the plugin folder inside it.
    projectName = "ConfigTrace"

    pluginConfiguration {
        version = project.version.toString()
        ideaVersion {
            sinceBuild = providers.gradleProperty("pluginSinceBuild")
            untilBuild = provider { null }
        }
    }
    pluginVerification {
        ides {
            recommended()
        }
    }
}

// Sandbox IDE that opens one of the synthetic projects in examples/ (default: payments-service).
//   ./gradlew :intellij-plugin:runIdeExample -Pexample=broken-service
val exampleProject = providers.gradleProperty("example").orElse("payments-service")
val examplesDir = rootProject.layout.projectDirectory.dir("examples")

intellijPlatformTesting {
    runIde {
        register("runIdeExample") {
            task {
                args(examplesDir.dir(exampleProject.get()).asFile.absolutePath)
                jvmArgumentProviders += CommandLineArgumentProvider {
                    listOf(
                        // Sandbox only: skip first-run dialogs so the example opens directly.
                        "-Didea.trust.all.projects=true",
                        "-Djb.consents.confirmation.enabled=false",
                        "-Djb.privacy.policy.text=<!--999.999-->",
                        "-Dide.show.tips.on.startup.default.value=false",
                        "-Didea.initially.ask.config=never",
                    )
                }
            }
        }
    }
}
