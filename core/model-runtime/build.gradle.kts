plugins { id("org.jetbrains.kotlin.jvm") }
dependencies {
    implementation(project(":core:ai"))
    implementation(project(":core:device"))
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
    testImplementation(kotlin("test"))
}
kotlin { jvmToolchain(17) }
