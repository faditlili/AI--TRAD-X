plugins {
 id("com.android.application")
 id("org.jetbrains.kotlin.plugin.compose")
 id("com.google.devtools.ksp")
}
android {
 namespace="com.aitradx.app"
 // AndroidX Compose 1.12.1 and related dependencies require API 37+.
 compileSdk=37
 defaultConfig {
  applicationId="com.aitradx.app"
  minSdk=26
  // Keep targetSdk unchanged until runtime behavior is validated.
  targetSdk=36
  testInstrumentationRunner="androidx.test.runner.AndroidJUnitRunner"
  versionCode=1
  versionName="0.1.0"
 }
 buildFeatures { compose=true }
 buildTypes {
  debug { applicationIdSuffix=".debug"; versionNameSuffix="-debug" }
  release {
   isMinifyEnabled=true
   proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"),"proguard-rules.pro")
  }
 }
}
ksp { arg("room.schemaLocation", "$projectDir/schemas") }
dependencies {
 implementation(project(":core:common"))
 implementation(project(":core:market-data"))
 implementation(project(":core:quant"))
 implementation(project(":core:risk"))
 implementation(project(":core:trading"))
 implementation(project(":core:ai"))
 implementation(project(":core:storage"))
 implementation(project(":core:security"))
 implementation(project(":core:device"))
 implementation(project(":core:strategy"))
 implementation(project(":core:backtest"))
 implementation(project(":core:model-runtime"))
 implementation(project(":core:provider-gateway"))
 val composeBom=platform("androidx.compose:compose-bom:2026.09.00")
 implementation(composeBom)
 androidTestImplementation(composeBom)
 implementation("androidx.activity:activity-compose:1.12.2")
 implementation("androidx.compose.ui:ui")
 implementation("androidx.compose.ui:ui-tooling-preview")
 implementation("androidx.compose.material3:material3")
 implementation("androidx.compose.material3:material3-adaptive-navigation-suite:1.4.0")
 implementation("androidx.compose.material:material-icons-extended")
 implementation("androidx.compose.material3.adaptive:adaptive:1.3.0")
 implementation("androidx.compose.material3.adaptive:adaptive-layout:1.3.0")
 implementation("androidx.compose.material3.adaptive:adaptive-navigation:1.3.0")
 implementation("androidx.navigation3:navigation3-runtime:1.2.0")
 implementation("androidx.navigation3:navigation3-ui:1.2.0")
 implementation("androidx.core:core-ktx:1.17.0")
 implementation("com.squareup.okhttp3:okhttp:5.5.1")
 implementation("androidx.room3:room3-runtime:3.0.3")
 implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
 implementation("net.zetetic:sqlcipher-android:4.22.0@aar")
 implementation("androidx.sqlite:sqlite:2.7.1")
 ksp("androidx.room3:room3-compiler:3.0.3")
 implementation("androidx.biometric:biometric:1.4.0")
 implementation("com.llamatik:core:2.6.0")
 implementation("androidx.lifecycle:lifecycle-runtime-compose:2.10.0")
 implementation("androidx.work:work-runtime-ktx:2.12.0")
 debugImplementation("androidx.compose.ui:ui-tooling")
 androidTestImplementation("androidx.test:runner:1.7.0")
 androidTestImplementation("androidx.test:core:1.7.0")
 androidTestImplementation("androidx.test.ext:junit:1.3.0")
 androidTestImplementation("junit:junit:4.13.2")
 testImplementation("junit:junit:4.13.2")
}
