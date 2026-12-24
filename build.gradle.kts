import io.gitlab.arturbosch.detekt.Detekt
import org.gradle.process.ExecOperations
import javax.inject.Inject

plugins {
    kotlin("jvm") version "2.0.21"
    kotlin("plugin.spring") version "2.0.21"
    kotlin("plugin.jpa") version "2.0.21"
    id("org.springframework.boot") version "3.4.5"
    id("io.spring.dependency-management") version "1.1.7"
    id("io.gitlab.arturbosch.detekt") version "1.23.8"
}

group = "com.aura"
version = "0.1.0"

// Workaround for Windows Java @argfile (Cp1251 vs UTF-8 on non-ASCII paths) and
// Kotlin 2.0.21 -Xfriend-paths / Detekt 1.23.8 CLI comma-splitting bugs.
val hasNonAsciiOrCommaPath = projectDir.absolutePath.any { it.code > 127 || it == ',' }
if (hasNonAsciiOrCommaPath) {
    layout.buildDirectory.set(gradle.gradleUserHomeDir.resolve("local-builds/${rootProject.name}"))
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

repositories {
    mavenCentral()
}

kotlin {
    compilerOptions {
        freeCompilerArgs.addAll("-Xjsr305=strict")
    }
}

allOpen {
    annotation("jakarta.persistence.Entity")
    annotation("jakarta.persistence.MappedSuperclass")
    annotation("jakarta.persistence.Embeddable")
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin")
    implementation("org.jetbrains.kotlin:kotlin-reflect")
    implementation("org.flywaydb:flyway-core")
    implementation("org.flywaydb:flyway-database-postgresql")
    runtimeOnly("org.postgresql:postgresql")

    detektPlugins("io.gitlab.arturbosch.detekt:detekt-formatting:1.23.8")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.testcontainers:junit-jupiter")
    testImplementation("org.testcontainers:postgresql")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

detekt {
    buildUponDefaultConfig = true
    autoCorrect = true
    config.setFrom(files("$projectDir/config/detekt/detekt.yml"))
}

interface ExecOpsHelper {
    @get:Inject
    val execOps: ExecOperations
}

if (projectDir.absolutePath.contains(",")) {
    val jdk21Launcher = javaToolchains.launcherFor(java.toolchain)
    val execOps = objects.newInstance(ExecOpsHelper::class.java).execOps
    tasks.named<Detekt>("detekt") {
        actions.clear()
        doLast {
            val detektCp = detektClasspath + pluginClasspath
            execOps.javaexec {
                executable = jdk21Launcher.get().executablePath.asFile.absolutePath
                workingDir = projectDir
                classpath = detektCp
                mainClass.set("io.gitlab.arturbosch.detekt.cli.Main")
                args(
                    "--input",
                    "src/main/kotlin,src/test/kotlin",
                    "--config",
                    "config/detekt/detekt.yml",
                    "--build-upon-default-config",
                    "--auto-correct",
                )
            }
        }
    }
}

tasks.withType<Test> {
    useJUnitPlatform()
    jvmArgs("-Xshare:off", "-XX:+EnableDynamicAgentLoading")
}
