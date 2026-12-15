package dev.slne.surf.survival.events.spleef.listener

import com.github.shynixn.mccoroutine.folia.entityDispatcher
import com.github.shynixn.mccoroutine.folia.launch
import dev.slne.surf.survival.events.spleef.config.SpleefConfig
import dev.slne.surf.survival.events.spleef.messaging.SpleefMessenger
import dev.slne.surf.survival.events.spleef.plugin
import dev.slne.surf.survival.events.spleef.service.SpleefService
import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.bukkit.entity.Snowball
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.entity.ProjectileHitEvent
import org.bukkit.util.Vector

object SpleefSnowballListener : Listener {

    private const val KNOCKBACK_LIFT = 0.3

    @EventHandler(ignoreCancelled = true)
    fun onSnowballHit(event: ProjectileHitEvent) {
        val snowball = event.entity as? Snowball ?: return
        val target = event.hitEntity as? Player ?: return
        val shooterId = snowball.ownerUniqueId ?: return
        if (shooterId == target.uniqueId) return

        if (!SpleefService.isAliveInRunningRound(shooterId)) return
        if (!SpleefService.isAliveInRunningRound(target.uniqueId)) return
        if (SpleefService.areTeammates(shooterId, target.uniqueId)) return

        SpleefService.recordAttack(target.uniqueId, shooterId)
        knockBack(target, snowball.velocity)

        val shooter = Bukkit.getPlayer(shooterId) ?: return
        plugin.launch(plugin.entityDispatcher(shooter)) {
            SpleefMessenger.playSnowballHit(shooter)
        }
    }

    private fun knockBack(target: Player, direction: Vector) {
        direction.y = 0.0
        if (direction.lengthSquared() < 1.0E-6) return

        val strength = SpleefConfig.getConfig().gameplay.snowballKnockbackStrength
        val push = direction.normalize().multiply(strength)
        target.velocity = Vector(push.x, KNOCKBACK_LIFT, push.z)
    }
}
