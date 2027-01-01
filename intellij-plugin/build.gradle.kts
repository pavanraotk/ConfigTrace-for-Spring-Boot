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

    // Secrets come from the environment (GitHub Actions secrets in release.yml); never commit them.
    signing {
        certificateChain = providers.environmentVariable("CERTIFICATE_CHAIN")
        privateKey = providers.environmentVariable("PRIVATE_KEY")
        password = providers.environmentVariable("PRIVATE_KEY_PASSWORD")
    }

    publishing {
        token = providers.environmentVariable("PUBLISH_TOKEN")
        // 1.2.0 goes to the default (stable) channel; 1.2.0-beta.1 goes to the "beta" channel.
        channels = provider {
            listOf(project.version.toString().substringAfter('-', "").substringBefore('.').ifEmpty { "default" })
        }
    }
}

// The large synthetic fixture is shared with the engine's tests.
tasks.test {
    val fixtures = rootProject.layout.projectDirectory.dir("core/src/test/resources/fixtures")
    inputs.dir(fixtures)
    systemProperty("configtrace.fixtures", fixtures.asFile.absolutePath)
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
