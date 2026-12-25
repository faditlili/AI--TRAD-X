plugins { id("org.jetbrains.kotlin.jvm") }
dependencies { implementation(project(":core:market-data")); implementation(project(":core:trading")); implementation(project(":core:strategy")); testImplementation(kotlin("test")) }
kotlin { jvmToolchain(17) }
