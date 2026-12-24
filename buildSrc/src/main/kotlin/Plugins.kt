object Plugins {

    const val JvmTestSuite = "jvm-test-suite"

    object Ktor {
        const val version = "3.6.3"
        const val plugin = "io.ktor.plugin"
    }

    const val KotlinSerialization = "org.jetbrains.kotlin.plugin.serialization"

    const val Java = "java"

    object Jacoco {
        const val version = "0.8.13"
        const val plugin = "jacoco"
        const val core = "org.jacoco:org.jacoco.core:$version"
    }

    object Dokka {
        const val version = "0.10.1"
        const val gradlePlugin = "org.jetbrains.dokka:dokka-gradle-plugin"
        const val plugin = "org.jetbrains.dokka"
    }

    object Detekt {
        const val version = "1.23.8"
        const val plugin = "io.gitlab.arturbosch.detekt"
    }

    const val KotlinGradlePlugin = "org.jetbrains.kotlin:kotlin-gradle-plugin:${Versions.KotlinVersion}"

    const val sonarQubePluginVersion = "3.0"
    const val sonarQubePlugin = "org.sonarqube"
}
