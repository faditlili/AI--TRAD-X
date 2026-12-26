pluginManagement {
    repositories {
        google()
        // Keep a second canonical Maven Central endpoint ahead of the Gradle
        // Plugin Portal. This prevents a transient Central endpoint failure
        // from making a published Kotlin Gradle plugin appear unavailable.
        maven { url = uri("https://repo.maven.apache.org/maven2") }
        mavenCentral()
        gradlePluginPortal()
    }
    // Resolve Kotlin plugins from their published implementation modules. This
    // avoids relying on plugin-marker lookup, which is unavailable in some clean CI runners.
    resolutionStrategy {
        eachPlugin {
            when (requested.id.id) {
                "org.jetbrains.kotlin.jvm" ->
                    useModule("org.jetbrains.kotlin:kotlin-gradle-plugin:${requested.version}")
                "org.jetbrains.kotlin.plugin.compose" ->
                    useModule("org.jetbrains.kotlin:compose-compiler-gradle-plugin:${requested.version}")
            }
        }
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "AI-TRAD-X"
include(
    ":app", ":core:common", ":core:market-data", ":core:quant", ":core:risk",
    ":core:trading", ":core:ai", ":core:storage", ":core:security", ":core:device",
    ":core:strategy", ":core:backtest", ":core:model-runtime", ":core:provider-gateway"
)
