package dev.slne.surf.survival.events.spleef.utils

internal val isFolia: Boolean by lazy {
    runCatching { Class.forName("io.papermc.paper.threadedregions.RegionizedServer") }.isSuccess
}
