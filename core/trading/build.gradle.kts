plugins { id("org.jetbrains.kotlin.jvm") }
dependencies {
    implementation(project(":core:risk"))
    implementation(project(":core:quant"))
    implementation(project(":core:strategy"))
    implementation(project(":core:market-data"))
    testImplementation(kotlin("test"))
}
kotlin { jvmToolchain(17) }
