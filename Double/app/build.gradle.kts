plugins {
 id("com.android.application")
 id("org.jetbrains.kotlin.android")
 id("org.jetbrains.kotlin.plugin.compose")
}

val doubleBuildNumber = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1

android {
 namespace = "ai.doubleassistant"
 compileSdk = 36
 defaultConfig {
  applicationId = "ai.doubleassistant"
  minSdk = 28
  targetSdk = 36
  versionCode = doubleBuildNumber
  versionName = "0.1.$doubleBuildNumber"
  ndk { abiFilters += "arm64-v8a" }
 }
 buildFeatures { compose = true }
 packaging {
  jniLibs {
   useLegacyPackaging = true
   keepDebugSymbols += setOf("**/libdouble_proot.so", "**/libdouble_loader.so")
  }
 }
 signingConfigs {
  create("doubleDebug") {
   storeFile = rootProject.file("debug.keystore")
   storePassword = "double-debug"
   keyAlias = "doubledebug"
   keyPassword = "double-debug"
  }
 }
 buildTypes {
  getByName("debug") {
   signingConfig = signingConfigs.getByName("doubleDebug")
  }
 }
 compileOptions {
  sourceCompatibility = JavaVersion.VERSION_17
  targetCompatibility = JavaVersion.VERSION_17
 }
}
kotlin {
 compilerOptions {
  jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
 }
}

dependencies {
 implementation(project(":core:agent"))
 implementation(project(":core:domain"))
 implementation(project(":core:memory"))
 implementation(platform("androidx.compose:compose-bom:2025.10.00"))
 implementation("androidx.activity:activity-compose:1.11.0")
 implementation("androidx.compose.ui:ui")
 implementation("androidx.compose.ui:ui-tooling-preview")
 implementation("androidx.compose.material3:material3")
 implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.4")
 implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
 implementation("com.google.ai.edge.litertlm:litertlm-android:0.18.0")
 debugImplementation("androidx.compose.ui:ui-tooling")
}
