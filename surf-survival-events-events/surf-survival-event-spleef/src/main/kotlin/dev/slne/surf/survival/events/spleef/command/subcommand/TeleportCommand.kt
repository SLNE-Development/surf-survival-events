package dev.slne.surf.survival.events.spleef.command.subcommand

import com.github.shynixn.mccoroutine.folia.entityDispatcher
import com.github.shynixn.mccoroutine.folia.globalRegionDispatcher
import dev.jorel.commandapi.CommandAPICommand
import dev.jorel.commandapi.kotlindsl.subcommand
import dev.slne.surf.api.core.messages.adventure.sendText
import dev.slne.surf.api.paper.command.executors.playerExecutorSuspend
import dev.slne.surf.survival.events.base.game.GameRegistry
import dev.slne.surf.survival.events.base.game.GameWorldService
import dev.slne.surf.survival.events.spleef.config.SpleefConfig
import dev.slne.surf.survival.events.spleef.game.SpleefGame
import dev.slne.surf.survival.events.spleef.plugin
import dev.slne.surf.survival.events.spleef.service.SpleefService
import dev.slne.surf.survival.events.spleef.utils.PermissionList
import kotlinx.coroutines.future.await
import kotlinx.coroutines.withContext
import org.bukkit.Location
import org.bukkit.World
import kotlin.coroutines.cancellation.CancellationException

fun CommandAPICommand.teleportCommand() = subcommand("tp") {
    withPermission(PermissionList.COMMAND_COMMUNITY_MANAGER)

    playerExecutorSuspend { player, _ ->
        val world = try {
            withContext(plugin.globalRegionDispatcher) { loadEventWorld() }
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            plugin.componentLogger.error("Failed to load the spleef event world.", e)
            player.sendText {
                appendErrorPrefix()
                error("Die Event-Welt konnte nicht geladen werden. Details stehen im Server-Log.")
            }
            return@playerExecutorSuspend
        }

        val spectatorSpawnSet = SpleefService.isSpectatorSpawnSet()
        val target = if (spectatorSpawnSet) {
            val spawn = SpleefConfig.getConfig().spectatorSpawn
            Location(world, spawn.x, spawn.y, spawn.z, spawn.yaw, spawn.pitch)
        } else {
            world.spawnLocation
        }

        val arrived = withContext(plugin.entityDispatcher(player)) {
            player.teleportAsync(target).await()
        }

        if (!arrived) {
            player.sendText {
                appendErrorPrefix()
                error("Der Teleport in die Event-Welt wurde abgelehnt. Versuch es noch einmal.")
            }
            return@playerExecutorSuspend
        }

        player.sendText {
            appendSuccessPrefix()
            success("Du bist in der Event-Welt")
            appendSpace()
            variableValue(world.key.asString())
            if (spectatorSpawnSet) {
                success(", im Wartebereich.")
            } else {
                success(". Der Wartebereich ist noch nicht gesetzt, darum bist du am Weltspawn.")
            }
        }
    }
}

private fun loadEventWorld(): World {
    GameWorldService.getEventWorld(SpleefGame.KEY)?.let { return it }

    val game = GameRegistry.getHandler(SpleefGame.KEY) ?: SpleefGame()
    return GameWorldService.loadOrCreateEventWorld(
        SpleefGame.KEY,
        game::customizeWorldCreator,
        game::customizeEventWorld
    )
}
