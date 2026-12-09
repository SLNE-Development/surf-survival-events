package dev.slne.surf.survival.events.spleef.command.subcommand

import dev.jorel.commandapi.CommandAPICommand
import dev.jorel.commandapi.kotlindsl.anyExecutor
import dev.jorel.commandapi.kotlindsl.subcommand
import dev.slne.surf.api.core.messages.adventure.sendText
import dev.slne.surf.survival.events.base.service.GameService
import dev.slne.surf.survival.events.spleef.command.util.requireActiveSpleef
import dev.slne.surf.survival.events.spleef.game.SpleefGame
import dev.slne.surf.survival.events.spleef.service.SpleefService
import dev.slne.surf.survival.events.spleef.service.StartRoundResult
import dev.slne.surf.survival.events.spleef.utils.PermissionList

fun CommandAPICommand.startCommand() = subcommand("start") {
    withPermission(PermissionList.COMMAND_COMMUNITY_MANAGER)

    anyExecutor { sender, _ ->
        if (!sender.requireActiveSpleef()) return@anyExecutor

        val result = GameService.withGameContext(SpleefGame.KEY) {
            SpleefService.startRound()
        }

        when (result) {
            StartRoundResult.STARTED -> sender.sendText {
                appendSuccessPrefix()
                success("Die Runde wird vorbereitet...")
            }

            StartRoundResult.ALREADY_RUNNING -> sender.sendText {
                appendErrorPrefix()
                error("Es läuft bereits eine Runde. Brich sie mit /spleef stop ab.")
            }

            StartRoundResult.CONFIG_INCOMPLETE -> sender.sendText {
                appendErrorPrefix()
                error("Die Konfiguration ist unvollständig. Siehe /spleef status.")
            }

            StartRoundResult.NO_PLAYERS -> sender.sendText {
                appendErrorPrefix()
                error("Es sind keine Spieler im Event.")
            }
        }
    }
}
