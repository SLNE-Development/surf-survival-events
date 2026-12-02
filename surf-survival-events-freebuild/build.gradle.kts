import dev.slne.surf.api.gradle.util.registerRequired
import dev.slne.surf.api.gradle.util.registerSoft

plugins {
    id("dev.slne.surf.api.gradle.paper-plugin")
}

surfPaperPluginApi {
    mainClass("dev.slne.surf.survival.events.freebuild.PaperMain")
    generateLibraryLoader(false)
    foliaSupported(true)

    withSurfNpc()

    authors.addAll("red")

    serverDependencies {
        registerRequired("surf-core-paper")
        registerSoft("surf-hud-paper")
    }
}

dependencies {
    compileOnly(libs.surf.core.api.paper)
    testImplementation(libs.surf.core.api.paper)
    compileOnly("dev.slne.surf.hud:surf-hud-api:1.0.1")
}