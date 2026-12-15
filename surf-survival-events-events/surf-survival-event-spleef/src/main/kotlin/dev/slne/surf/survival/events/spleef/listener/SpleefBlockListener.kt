package dev.slne.surf.survival.events.spleef.listener

import dev.slne.surf.api.paper.event.cancel
import dev.slne.surf.survival.events.spleef.command.util.ArenaSelection
import dev.slne.surf.survival.events.spleef.service.SpleefArena
import dev.slne.surf.survival.events.spleef.service.SpleefKit
import dev.slne.surf.survival.events.spleef.service.SpleefService
import dev.slne.surf.survival.events.spleef.service.isSpleefEventPlayer
import org.bukkit.GameMode
import org.bukkit.Material
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.block.BlockBreakEvent
import org.bukkit.event.block.BlockPlaceEvent

object SpleefBlockListener : Listener {

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onBlockBreak(event: BlockBreakEvent) {
        val player = event.player

        if (ArenaSelection.isActive(player.uniqueId)) {
            event.cancel()
            return
        }

        if (player.gameMode == GameMode.CREATIVE) return
        if (!isSpleefEventPlayer(player.uniqueId)) return

        if (!SpleefService.isAliveInRunningRound(player.uniqueId) || !SpleefArena.isBreakable(event.block)) {
            event.cancel()
            return
        }

        event.isDropItems = false
        event.expToDrop = 0
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun trackBrokenBlock(event: BlockBreakEvent) {
        val player = event.player
        if (player.gameMode == GameMode.CREATIVE) return
        if (!SpleefService.isAliveInRunningRound(player.uniqueId)) return
        if (!SpleefArena.isBreakable(event.block)) return

        SpleefArena.track(event.block)

        if (event.block.type == Material.SNOW_BLOCK) {
            SpleefKit.grantSnowballs(player)
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onBlockPlace(event: BlockPlaceEvent) {
        val player = event.player
        if (player.gameMode == GameMode.CREATIVE) return
        if (!isSpleefEventPlayer(player.uniqueId)) return

        event.cancel()
    }
}
