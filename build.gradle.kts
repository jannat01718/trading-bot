buildscript {
    dependencies {
        // AGP 9-এর built-in Kotlin-কে এই সংস্করণে তোলে; নিচের compose plugin-এর সংস্করণের সমান রাখতে হবে
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.21")
    }
}

plugins {
    id("com.android.application") version "9.5.3" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
    id("com.google.devtools.ksp") version "2.3.16" apply false
}
