package dev.slne.surf.survival.events.spleef.listener

import dev.slne.surf.api.paper.event.cancel
import dev.slne.surf.survival.events.spleef.config.SpleefConfig
import dev.slne.surf.survival.events.spleef.service.SpleefService
import dev.slne.surf.survival.events.spleef.service.currentSpleefContext
import dev.slne.surf.survival.events.spleef.service.isSpleefEventPlayer
import org.bukkit.entity.Entity
import org.bukkit.entity.Player
import org.bukkit.entity.Projectile
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.entity.EntityDamageEvent
import org.bukkit.event.entity.PlayerDeathEvent
import org.bukkit.event.player.PlayerRespawnEvent

object SpleefDamageListener : Listener {

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onEntityDamage(event: EntityDamageEvent) {
        val player = event.entity as? Player ?: return
        val uuid = player.uniqueId
        if (!isSpleefEventPlayer(uuid)) return

        if (!SpleefService.isAliveInRunningRound(uuid)) {
            event.cancel()
            if (event.cause == EntityDamageEvent.DamageCause.VOID) {
                val spleefContext = currentSpleefContext() ?: return
                context(spleefContext) {
                    SpleefService.rescueFromVoid(player)
                }
            }
            return
        }

        if (event is EntityDamageByEntityEvent) {
            val attacker = event.damager.attackingPlayer()
            if (attacker != null && attacker.uniqueId != uuid) {
                if (!SpleefService.isAliveInRunningRound(attacker.uniqueId)) {
                    event.cancel()
                    return
                }
                SpleefService.recordAttack(uuid, attacker.uniqueId)
            }
        }

        val lethal = event.cause == EntityDamageEvent.DamageCause.VOID ||
                event.finalDamage >= player.health + player.absorptionAmount
        if (!lethal) return

        event.cancel()
        val spleefContext = currentSpleefContext() ?: return
        context(spleefContext) {
            SpleefService.eliminate(player)
        }
    }

    @EventHandler
    fun onPlayerDeath(event: PlayerDeathEvent) {
        val player = event.entity
        if (!isSpleefEventPlayer(player.uniqueId)) return

        event.drops.clear()
        event.droppedExp = 0
        event.deathMessage(null)

        val spleefContext = currentSpleefContext() ?: return
        context(spleefContext) {
            SpleefService.eliminate(player)
        }
    }

    @EventHandler
    fun onPlayerRespawn(event: PlayerRespawnEvent) {
        if (!isSpleefEventPlayer(event.player.uniqueId)) return
        val spleefContext = currentSpleefContext() ?: return

        event.respawnLocation = SpleefConfig.getConfig().spectatorSpawn.toLocation(spleefContext)
    }

    private fun Entity.attackingPlayer(): Player? = when (this) {
        is Player -> this
        is Projectile -> shooter as? Player
        else -> null
    }
}
