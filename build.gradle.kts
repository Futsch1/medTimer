// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.androidx.room) apply false
    alias(libs.plugins.androidx.navigation.safeargs) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
}

buildscript {
    repositories {
        google()
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        maven { url = uri("https://jitpack.io") }
    }
    dependencies {
        classpath(libs.r8)
        classpath(libs.kotlin.gradle.plugin)
    }
}
