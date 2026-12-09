package dev.slne.surf.survival.events.spleef.listener

import dev.slne.surf.survival.events.spleef.command.util.ArenaSelection
import dev.slne.surf.survival.events.spleef.command.util.ArenaSelectionFeedback
import dev.slne.surf.survival.events.spleef.scoreboard.removeFromSpleefScoreboard
import dev.slne.surf.survival.events.spleef.service.SpleefService
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerKickEvent
import org.bukkit.event.player.PlayerQuitEvent

object SpleefConnectionListener : Listener {

    @EventHandler
    fun onPlayerJoin(event: PlayerJoinEvent) {
        SpleefService.applyPendingRestore(event.player)
    }

    @EventHandler
    fun onPlayerQuit(event: PlayerQuitEvent) = cleanup(event.player)

    @EventHandler
    fun onPlayerKick(event: PlayerKickEvent) = cleanup(event.player)

    private fun cleanup(player: Player) {
        ArenaSelection.disable(player.uniqueId)
        ArenaSelectionFeedback.stop(player.uniqueId)
        player.removeFromSpleefScoreboard()
    }
}
