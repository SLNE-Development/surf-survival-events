package dev.slne.surf.survival.events.spleef.listener

import dev.slne.surf.api.paper.event.cancel
import dev.slne.surf.survival.events.spleef.service.isSpleefEventPlayer
import org.bukkit.GameMode
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityPickupItemEvent
import org.bukkit.event.entity.FoodLevelChangeEvent
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.event.player.PlayerDropItemEvent
import org.bukkit.event.player.PlayerSwapHandItemsEvent

object SpleefRestrictionListener : Listener {

    private fun isRestricted(player: Player): Boolean {
        return player.gameMode != GameMode.CREATIVE && isSpleefEventPlayer(player.uniqueId)
    }

    @EventHandler(ignoreCancelled = true)
    fun onFoodLevelChange(event: FoodLevelChangeEvent) {
        val player = event.entity as? Player ?: return
        if (!isSpleefEventPlayer(player.uniqueId)) return

        if (event.foodLevel < player.foodLevel) {
            event.cancel()
        }
    }

    @EventHandler(ignoreCancelled = true)
    fun onPlayerDropItem(event: PlayerDropItemEvent) {
        if (isRestricted(event.player)) event.cancel()
    }

    @EventHandler(ignoreCancelled = true)
    fun onInventoryClick(event: InventoryClickEvent) {
        val player = event.whoClicked as? Player ?: return
        if (isRestricted(player)) event.cancel()
    }

    @EventHandler(ignoreCancelled = true)
    fun onInventoryDrag(event: InventoryDragEvent) {
        val player = event.whoClicked as? Player ?: return
        if (isRestricted(player)) event.cancel()
    }

    @EventHandler(ignoreCancelled = true)
    fun onPlayerSwapHandItems(event: PlayerSwapHandItemsEvent) {
        if (isRestricted(event.player)) event.cancel()
    }

    @EventHandler(ignoreCancelled = true)
    fun onEntityPickupItem(event: EntityPickupItemEvent) {
        val player = event.entity as? Player ?: return
        if (isRestricted(player)) event.cancel()
    }
}
