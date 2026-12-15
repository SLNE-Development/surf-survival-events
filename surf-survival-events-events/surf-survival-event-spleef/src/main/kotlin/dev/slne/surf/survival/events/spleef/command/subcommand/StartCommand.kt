package dev.slne.surf.survival.events.spleef.command.subcommand

import dev.jorel.commandapi.CommandAPICommand
import dev.jorel.commandapi.kotlindsl.anyExecutor
import dev.jorel.commandapi.kotlindsl.multiLiteralArgument
import dev.jorel.commandapi.kotlindsl.subcommand
import dev.slne.surf.api.core.messages.adventure.sendText
import dev.slne.surf.survival.events.base.service.GameService
import dev.slne.surf.survival.events.spleef.command.util.requireActiveSpleef
import dev.slne.surf.survival.events.spleef.game.SpleefGame
import dev.slne.surf.survival.events.spleef.service.SpleefMode
import dev.slne.surf.survival.events.spleef.service.SpleefService
import dev.slne.surf.survival.events.spleef.service.StartRoundResult
import dev.slne.surf.survival.events.spleef.utils.PermissionList

fun CommandAPICommand.startCommand() = subcommand("start") {
    withPermission(PermissionList.COMMAND_COMMUNITY_MANAGER)
    multiLiteralArgument("mode", "solo", "teams", optional = true)

    anyExecutor { sender, args ->
        if (!sender.requireActiveSpleef()) return@anyExecutor

        val mode = if (args["mode"] == "teams") SpleefMode.TEAMS else SpleefMode.SOLO

        val result = GameService.withGameContext(SpleefGame.KEY) {
            SpleefService.startRound(mode)
        }

        when (result) {
            StartRoundResult.STARTED -> sender.sendText {
                appendSuccessPrefix()
                success(if (mode == SpleefMode.TEAMS) "Die Team-Runde wird vorbereitet..." else "Die Runde wird vorbereitet...")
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

            StartRoundResult.NOT_ENOUGH_PLAYERS_FOR_TEAMS -> sender.sendText {
                appendErrorPrefix()
                error("Für eine Team-Runde braucht es mindestens")
                appendSpace()
                variableValue(SpleefService.teamCount().toString())
                appendSpace()
                error("Spieler.")
            }
        }
    }
}
