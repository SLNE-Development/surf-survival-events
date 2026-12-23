package dev.slne.surf.survival.events.spleef.command.util

import dev.slne.surf.survival.events.spleef.service.SpleefVariant
import org.bukkit.Location
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

object ArenaSelection {
    private val activeTargets = ConcurrentHashMap<UUID, SpleefVariant>()
    private val pendingPos1 = ConcurrentHashMap<UUID, Location>()

    fun isActive(uuid: UUID): Boolean = activeTargets.containsKey(uuid)

    fun targetOf(uuid: UUID): SpleefVariant? = activeTargets[uuid]

    fun toggle(uuid: UUID, variant: SpleefVariant): Boolean {
        pendingPos1.remove(uuid)

        if (activeTargets.remove(uuid, variant)) return false

        activeTargets[uuid] = variant
        return true
    }

    fun disable(uuid: UUID) {
        activeTargets.remove(uuid)
        pendingPos1.remove(uuid)
    }

    fun offerBlock(uuid: UUID, location: Location): Pair<Location, Location>? {
        val pos1 = pendingPos1.putIfAbsent(uuid, location) ?: return null

        pendingPos1.remove(uuid)
        return pos1 to location
    }
}
