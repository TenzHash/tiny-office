plugins {
    id("com.android.application") version "9.5.3" apply false
    // Compose compiler plugin: its version tracks the Kotlin version (2.x+).
    // AGP 9 ships built-in Kotlin, so org.jetbrains.kotlin.android is no longer applied.
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.21" apply false
}
