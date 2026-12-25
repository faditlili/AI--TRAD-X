plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android { namespace="com.aitradx.app"; compileSdk=35
 defaultConfig { applicationId="com.aitradx.app"; minSdk=26; targetSdk=35; versionCode=1; versionName="0.1.0" }
}
dependencies {
 implementation(project(":core:common")); implementation(project(":core:market-data"))
 implementation(project(":core:quant")); implementation(project(":core:risk"))
 implementation(project(":core:trading")); implementation(project(":core:ai")); implementation(project(":core:storage"))
}
