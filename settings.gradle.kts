pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        mavenLocal()
        google()
        mavenCentral()
        // karoo-ext is published on GitHub Packages, which always needs a GitHub
        // username + token (read:packages), even for public packages.
        // Set gpr.user / gpr.key in ~/.gradle/gradle.properties, or USERNAME / TOKEN env vars.
        // In GitHub Actions the built-in GITHUB_TOKEN is used (see .github/workflows/build.yml).
        maven {
            url = uri("https://maven.pkg.github.com/hammerheadnav/karoo-ext")
            credentials {
                username = providers.gradleProperty("gpr.user").orNull ?: System.getenv("USERNAME")
                password = providers.gradleProperty("gpr.key").orNull ?: System.getenv("TOKEN")
            }
        }
    }
}

rootProject.name = "karoo-magic-buckets"
include(":app")
