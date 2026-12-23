package dev.slne.surf.survival.events.spleef.game

import dev.slne.surf.survival.events.base.game.GameContext
import dev.slne.surf.survival.events.base.game.GameHandler
import dev.slne.surf.survival.events.base.game.GameKey
import dev.slne.surf.survival.events.base.game.GameOptions
import dev.slne.surf.survival.events.base.game.GameStopReason
import dev.slne.surf.survival.events.base.game.ParticipantRole
import dev.slne.surf.survival.events.base.game.PlayerRemoveReason
import dev.slne.surf.survival.events.base.game.RunningJoinPolicy
import dev.slne.surf.survival.events.base.game.RunningJoinResult
import dev.slne.surf.survival.events.base.service.GameService
import dev.slne.surf.survival.events.spleef.plugin
import dev.slne.surf.survival.events.spleef.service.SpleefService
import dev.slne.surf.survival.events.spleef.sidebar.addToSpleefSidebar
import dev.slne.surf.survival.events.spleef.sidebar.closeSpleefSidebar
import dev.slne.surf.survival.events.spleef.sidebar.openSpleefSidebar
import dev.slne.surf.survival.events.spleef.sidebar.removeFromSpleefSidebar
import org.bukkit.Difficulty
import org.bukkit.GameRules
import org.bukkit.World
import org.bukkit.entity.Player
import java.util.UUID
import dev.slne.surf.survival.events.base.game.GameMode as EventGameMode

class SpleefGame : GameHandler {
    companion object {
        val KEY = GameKey.builder<SpleefGame>()
            .key("spleef")
            .displayName("SPLEEF")
            .skullTexture("eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvM2VkMWFiYTczZjYzOWY0YmM0MmJkNDgxOTZjNzE1MTk3YmUyNzEyYzNiOTYyYzk3ZWJmOWU5ZWQ4ZWZhMDI1In19fQ")
            .build()
    }

    override val options: GameOptions
        get() = GameOptions(
            minPlayersToStart = 1,
            mode = EventGameMode.ELIMINATION,
            runningJoinPolicy = RunningJoinPolicy.CUSTOM
        )

    override fun customizeEventWorld(world: World) {
        world.setGameRule(GameRules.PVP, false)
        world.setGameRule(GameRules.FALL_DAMAGE, false)
        world.setGameRule(GameRules.BLOCK_DROPS, false)
        world.setGameRule(GameRules.SPAWN_MOBS, false)
        world.setGameRule(GameRules.SHOW_DEATH_MESSAGES, false)
        world.setGameRule(GameRules.IMMEDIATE_RESPAWN, true)
        world.setGameRule(GameRules.ADVANCE_WEATHER, false)
        world.setGameRule(GameRules.ADVANCE_TIME, false)
        world.setGameRule(GameRules.RANDOM_TICK_SPEED, 0)

        world.difficulty = Difficulty.EASY
        world.time = 6000L
    }

    context(context: GameContext)
    override suspend fun onStarting() {
        SpleefService.validateConfig()
    }

    context(context: GameContext)
    override suspend fun onStarted() {
        SpleefService.onSessionStarted()

        openSpleefSidebar()
        context.onlineEventPlayers.forEach { it.addToSpleefSidebar() }

        plugin.logger.info(
            "Starting ${context.key.displayName} in ${context.eventWorldName}: " +
                    "players=${context.activePlayerCount}"
        )
    }

    context(context: GameContext)
    override suspend fun onRunningJoin(player: Player): RunningJoinResult {
        return if (SpleefService.isExcluded(player.uniqueId)) {
            RunningJoinResult.JOINED_AS_SPECTATOR
        } else {
            RunningJoinResult.JOINED_AS_RESERVE
        }
    }

    context(context: GameContext)
    override suspend fun onRunningPlayerJoin(player: Player) = onLateJoin(player)

    context(context: GameContext)
    override suspend fun onRunningReserveJoin(player: Player) = onLateJoin(player)

    context(context: GameContext)
    override suspend fun onRunningSpectatorJoin(player: Player) = onLateJoin(player)

    context(context: GameContext)
    private fun onLateJoin(player: Player) {
        player.addToSpleefSidebar()
        SpleefService.sendToWaitingArea(player)
    }

    context(context: GameContext)
    override suspend fun onParticipantRemove(
        uuid: UUID,
        player: Player?,
        role: ParticipantRole,
        reason: PlayerRemoveReason
    ) {
        SpleefService.onParticipantRemoved(uuid, player, reason)
        player?.removeFromSpleefSidebar()
    }

    context(context: GameContext)
    override suspend fun onStop(reason: GameStopReason) {
        closeSpleefSidebar()
        SpleefService.onSessionStopped()

        if (plugin.isEnabled) {
            context.onlineEventPlayers.forEach { player ->
                GameService.teleportToServerLobby(player)
            }
        }

        plugin.logger.info("Spleef stopped because of $reason")
    }
}
