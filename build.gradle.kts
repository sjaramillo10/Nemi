plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.spotless)
}

allprojects {
    repositories {
        google()
        mavenCentral()
    }
}

spotless {
    java {
        target("app/src/main/java/**/*.java", "app/src/test/java/**/*.java")
        googleJavaFormat(libs.versions.google.java.format.get()).aosp().cleanup(false)
    }
}
