package dev.slne.surf.survival.events.spleef.listener

import dev.slne.surf.survival.events.spleef.config.SpleefConfig
import dev.slne.surf.survival.events.spleef.service.SpleefService
import dev.slne.surf.survival.events.spleef.service.currentSpleefContext
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerMoveEvent

object SpleefMovementListener : Listener {

    @EventHandler(ignoreCancelled = true)
    fun onPlayerMove(event: PlayerMoveEvent) {
        val from = event.from
        val to = event.to
        val player = event.player

        if ((from.x != to.x || from.z != to.z) && SpleefService.isFrozen(player.uniqueId)) {
            event.to = from.clone().apply {
                y = to.y
                yaw = to.yaw
                pitch = to.pitch
            }
            return
        }

        if (!event.hasChangedBlock()) return
        if (!SpleefService.isAliveInRunningRound(player.uniqueId)) return

        val arena = SpleefConfig.getConfig().arenaOf(SpleefService.variant())
        if (!arena.deathHeightEnabled || to.y >= arena.deathHeight) return

        val spleefContext = currentSpleefContext() ?: return
        context(spleefContext) {
            SpleefService.eliminate(player)
        }
    }
}
