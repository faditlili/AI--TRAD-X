plugins { id("org.jetbrains.kotlin.jvm") }
dependencies { implementation(project(":core:common")); implementation(project(":core:ai")); testImplementation(kotlin("test")) }
kotlin { jvmToolchain(17) }
