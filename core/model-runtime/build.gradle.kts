plugins { id("org.jetbrains.kotlin.jvm") }
dependencies { implementation(project(":core:ai")); implementation(project(":core:device")); testImplementation(kotlin("test")) }
kotlin { jvmToolchain(17) }
