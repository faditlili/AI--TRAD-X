pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS); repositories { google(); mavenCentral() } }
rootProject.name = "AI-TRAD-X"
include(":app", ":core:common", ":core:market-data", ":core:quant", ":core:risk", ":core:trading", ":core:ai", ":core:storage", ":core:security", ":core:device", ":core:strategy", ":core:backtest", ":core:model-runtime", ":core:provider-gateway")
