import dev.slne.surf.api.gradle.util.slneReleases

buildscript {
    repositories {
        gradlePluginPortal()
        maven("https://reposilite.slne.dev/releases")
    }
    dependencies {
        classpath("dev.slne.surf.api:surf-api-gradle-plugin:+")
    }
}

allprojects {
    group = "dev.slne.surf.survival.events"
    version = findProperty("version") as String

    // surf-api's withCore…() adds surf-core-api-* as "+"; pin the restructured 3.0 API.
    configurations.configureEach {
        resolutionStrategy.eachDependency {
            if (requested.group == "dev.slne.surf.core" && requested.name.startsWith("surf-core-api-")) {
                useVersion("3.0.0")
                because("surf-core 3.0.0 restructured the API (dev.slne.surf.core.api.*)")
            }
        }
    }
}

subprojects {
    afterEvaluate {
        plugins.withType<PublishingPlugin> {
            configure<PublishingExtension> {
                repositories {
                    slneReleases()
                }
            }
        }
    }
}