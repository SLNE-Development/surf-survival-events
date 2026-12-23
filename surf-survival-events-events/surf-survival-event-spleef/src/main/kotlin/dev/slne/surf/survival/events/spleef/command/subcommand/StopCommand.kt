package dev.slne.surf.survival.events.spleef.command.subcommand

import dev.jorel.commandapi.CommandAPICommand
import dev.jorel.commandapi.kotlindsl.anyExecutor
import dev.jorel.commandapi.kotlindsl.subcommand
import dev.slne.surf.api.core.messages.adventure.sendText
import dev.slne.surf.survival.events.base.service.GameService
import dev.slne.surf.survival.events.spleef.command.util.requireActiveSpleef
import dev.slne.surf.survival.events.spleef.game.SpleefGame
import dev.slne.surf.survival.events.spleef.service.SpleefService
import dev.slne.surf.survival.events.spleef.utils.PermissionList

fun CommandAPICommand.stopCommand() = subcommand("stop") {
    withPermission(PermissionList.COMMAND_COMMUNITY_MANAGER)

    anyExecutor { sender, _ ->
        if (!sender.requireActiveSpleef()) return@anyExecutor

        val stopped = GameService.withGameContext(SpleefGame.KEY) {
            SpleefService.stopRound()
        }

        if (!stopped) {
            sender.sendText {
                appendErrorPrefix()
                error("Es läuft aktuell keine Runde.")
            }
            return@anyExecutor
        }

        sender.sendText {
            appendSuccessPrefix()
            success("Die Runde wurde abgebrochen.")
        }
    }
}
