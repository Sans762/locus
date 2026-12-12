plugins { id("org.jetbrains.kotlin.jvm") version "2.2.20" }
kotlin { jvmToolchain(17) }
dependencies {
    implementation(project(":core:domain"))
    testImplementation(kotlin("test"))
}
