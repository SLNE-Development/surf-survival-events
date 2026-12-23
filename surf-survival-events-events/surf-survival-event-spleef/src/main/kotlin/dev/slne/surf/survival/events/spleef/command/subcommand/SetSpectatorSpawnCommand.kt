package dev.slne.surf.survival.events.spleef.command.subcommand

import dev.jorel.commandapi.CommandAPICommand
import dev.jorel.commandapi.kotlindsl.playerExecutor
import dev.jorel.commandapi.kotlindsl.subcommand
import dev.slne.surf.api.core.messages.adventure.sendText
import dev.slne.surf.survival.events.base.util.toGamePosition
import dev.slne.surf.survival.events.spleef.command.util.readable
import dev.slne.surf.survival.events.spleef.command.util.requireSpleefWorld
import dev.slne.surf.survival.events.spleef.config.SpleefConfig
import dev.slne.surf.survival.events.spleef.utils.PermissionList

fun CommandAPICommand.setSpectatorSpawnCommand() = subcommand("set-spectator-spawn") {
    withPermission(PermissionList.COMMAND_COMMUNITY_MANAGER)

    playerExecutor { player, _ ->
        if (!player.requireSpleefWorld()) return@playerExecutor

        val position = player.location.toGamePosition()
        SpleefConfig.edit {
            spectatorSpawn = position
        }

        player.sendText {
            appendSuccessPrefix()
            success("Der Zuschauer-Spawn wurde gesetzt:")
            appendSpace()
            variableValue(position.readable())
        }
    }
}
