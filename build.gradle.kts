import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    kotlin("jvm") version "2.5.0"
    application
    alias(libs.plugins.vaadin)
}

defaultTasks("clean", "build")

repositories {
    mavenCentral()
}

tasks.withType<KotlinCompile> {
    // Vaadin 25 requires JDK 21+
    compilerOptions.jvmTarget = JvmTarget.JVM_21
}

tasks.withType<Test> {
    useJUnitPlatform()
    testLogging {
        // to see the stacktraces of failed tests in the CI console.
        exceptionFormat = TestExceptionFormat.FULL
        showCauses = true
    }
}

// Skipped where git or .git is missing: the Docker build, a ZIP download, the Windows CI runner
// (whose binary is git.exe). CI's design-tripwires job runs the script regardless.
val canRunTripwires = file(".git").exists() &&
        System.getenv("PATH").orEmpty().split(File.pathSeparator).any { File(it, "git").canExecute() }
val verifyDesignTripwires: TaskProvider<Exec> = tasks.register<Exec>("verifyDesignTripwires") {
    group = "verification"
    description = "Runs design/verify_design_tripwires.sh"
    onlyIf("needs a git checkout and git on the PATH") { canRunTripwires }
    commandLine("bash", "design/verify_design_tripwires.sh")
}
tasks.check { dependsOn(verifyDesignTripwires) }

// v-herd.app builds with `./gradlew stage`, so that task name switches production mode on and
// `./gradlew run` stays a dev build. `-Pvaadin.productionMode` overrides this either way.
// Must precede `dependencies`, which reads the effective mode to exclude vaadin-dev.
vaadin {
    productionMode = gradle.startParameter.taskNames.contains("stage")
}

// What v-herd.app's Gradle buildpack runs; the Procfile starts the result.
tasks.register("stage") {
    group = "build"
    description = "Builds the production app into build/install/, for v-herd.app"
    dependsOn(tasks.installDist)
}

dependencies {
    // Vaadin-related dependencies
    implementation(libs.vaadin.core) {
        if (vaadin.effective.productionMode.get()) {
            exclude(module = "vaadin-dev")
        }
    }
    implementation(libs.vok.db)
    implementation(libs.karibu.dsl.v23)
    implementation(libs.vaadin.security.simple)
    implementation(libs.vaadin.boot)

    // logging
    // currently we are logging through the SLF4J API to SLF4J-Simple. See src/main/resources/simplelogger.properties file for the logger configuration
    implementation(libs.slf4j.simple)

    // db
    implementation(libs.hikaricp)
    implementation(libs.flyway)
    implementation(libs.h2)

    // test support
    testImplementation(libs.karibu.testing)
    testImplementation(libs.junit)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

java {
    // Vaadin 25 requires JDK 21+
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}

application {
    mainClass = "com.vaadin.securitydemo.MainKt"
}
