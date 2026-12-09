package dev.slne.surf.survival.events.spleef.command.util

import org.bukkit.Location
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

object ArenaSelection {
    private val activePlayers: MutableSet<UUID> = ConcurrentHashMap.newKeySet()
    private val pendingPos1 = ConcurrentHashMap<UUID, Location>()

    fun isActive(uuid: UUID): Boolean = uuid in activePlayers

    fun toggle(uuid: UUID): Boolean {
        pendingPos1.remove(uuid)

        if (activePlayers.remove(uuid)) return false

        activePlayers.add(uuid)
        return true
    }

    fun disable(uuid: UUID) {
        activePlayers.remove(uuid)
        pendingPos1.remove(uuid)
    }

    fun offerBlock(uuid: UUID, location: Location): Pair<Location, Location>? {
        val pos1 = pendingPos1.putIfAbsent(uuid, location) ?: return null

        pendingPos1.remove(uuid)
        return pos1 to location
    }
}
