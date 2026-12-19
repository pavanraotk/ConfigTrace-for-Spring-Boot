plugins {
    `java-library`
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

repositories {
    mavenCentral()
}

dependencies {
    // Platform-independent: no IntelliJ APIs here (PRD NFR-005).
    implementation(libs.snakeyaml.engine)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
    // Fixture tests compare output with golden files. Regenerate them after an intended change with:
    //   ./gradlew :core:test -PupdateGolden=true   (then review the diff)
    systemProperty("configtrace.fixtures", layout.projectDirectory.dir("src/test/resources/fixtures").asFile.absolutePath)
    systemProperty("configtrace.updateGolden", providers.gradleProperty("updateGolden").getOrElse("false"))
    inputs.dir("src/test/resources/fixtures")
}
