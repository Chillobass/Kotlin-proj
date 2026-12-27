import io.spring.gradle.dependencymanagement.dsl.DependencyManagementExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension
import org.jlleitschuh.gradle.ktlint.KtlintExtension

plugins {
    alias(libs.plugins.ktlint)
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.spring) apply false
    alias(libs.plugins.spring.boot) apply false
    alias(libs.plugins.spring.dependency.management) apply false
}

val serverLibs = libs
val springBootBom = serverLibs.spring.boot.bom.get()
val springBootBomCoordinates =
    "${springBootBom.module.group}:${springBootBom.module.name}:${springBootBom.versionConstraint.requiredVersion}"

ktlint {
    version.set("1.5.0")
}

repositories {
    mavenCentral()
}

subprojects {
    apply(plugin = serverLibs.plugins.ktlint.get().pluginId)
    extensions.configure<KtlintExtension> {
        version.set("1.5.0")
    }
    apply(plugin = serverLibs.plugins.kotlin.jvm.get().pluginId)
    apply(plugin = serverLibs.plugins.kotlin.spring.get().pluginId)
    apply(plugin = serverLibs.plugins.spring.dependency.management.get().pluginId)

    group = "tenderhub"
    version = "0.1.0"

    repositories {
        mavenCentral()
    }

    extensions.configure<DependencyManagementExtension> {
        imports {
            mavenBom(springBootBomCoordinates)
        }
    }

    extensions.configure<KotlinJvmProjectExtension> {
        jvmToolchain(21)
        compilerOptions {
            freeCompilerArgs.addAll("-Xjsr305=strict")
        }
    }

    dependencies {
        "testImplementation"(serverLibs.junit.jupiter)
        "testRuntimeOnly"(serverLibs.junit.platform.launcher)
    }

    tasks.withType<Test> {
        useJUnitPlatform()
        testLogging {
            events("passed", "skipped", "failed")
            exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        }
    }
}
