plugins { id("org.jetbrains.kotlin.jvm") }
dependencies { implementation(project(":core:risk")); implementation(project(":core:quant")); implementation(project(":core:strategy")); testImplementation(kotlin("test")) }
kotlin { jvmToolchain(17) }
