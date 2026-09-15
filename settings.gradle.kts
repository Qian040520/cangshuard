pluginManagement {
    repositories {
        maven { url = uri("https://repo1.maven.org/maven2") }
        maven { url = uri("https://mirrors.aliyun.com/maven-public/") }
        mavenCentral()
        google()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        maven { url = uri("https://mirrors.aliyun.com/maven-public/") }
        google()
        mavenCentral()
    }
}

rootProject.name = "Cangshu-ard"
include(":app")
