plugins { id("org.jetbrains.kotlin.jvm") }
dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:ai"))
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
    testImplementation(kotlin("test"))
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
}
kotlin { jvmToolchain(17) }
