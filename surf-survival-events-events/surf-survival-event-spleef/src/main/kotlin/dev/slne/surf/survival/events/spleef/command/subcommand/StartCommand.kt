package dev.slne.surf.survival.events.spleef.command.subcommand

import dev.jorel.commandapi.CommandAPICommand
import dev.jorel.commandapi.kotlindsl.anyExecutor
import dev.jorel.commandapi.kotlindsl.integerArgument
import dev.jorel.commandapi.kotlindsl.subcommand
import dev.slne.surf.api.core.messages.adventure.sendText
import dev.slne.surf.survival.events.base.service.GameService
import dev.slne.surf.survival.events.spleef.command.ROOT_COMMAND
import dev.slne.surf.survival.events.spleef.command.util.requireActiveSpleef
import dev.slne.surf.survival.events.spleef.game.SpleefGame
import dev.slne.surf.survival.events.spleef.service.SpleefMode
import dev.slne.surf.survival.events.spleef.service.SpleefService
import dev.slne.surf.survival.events.spleef.service.SpleefVariant
import dev.slne.surf.survival.events.spleef.service.StartRoundResult
import dev.slne.surf.survival.events.spleef.utils.PermissionList
import org.bukkit.command.CommandSender

fun CommandAPICommand.startCommand(variant: SpleefVariant) = subcommand("start") {
    withPermission(PermissionList.COMMAND_COMMUNITY_MANAGER)

    anyExecutor { sender, _ ->
        startRound(sender, variant, SpleefMode.SOLO, SpleefService.defaultTeamCount())
    }

    subcommand("solo") {
        anyExecutor { sender, _ ->
            startRound(sender, variant, SpleefMode.SOLO, SpleefService.defaultTeamCount())
        }
    }

    subcommand("teams") {
        integerArgument("count", min = SpleefService.MIN_TEAM_COUNT, max = SpleefService.maxTeamCount(), optional = true)

        anyExecutor { sender, args ->
            val teamCount = args["count"] as? Int ?: SpleefService.defaultTeamCount()
            startRound(sender, variant, SpleefMode.TEAMS, teamCount)
        }
    }
}

private fun startRound(sender: CommandSender, variant: SpleefVariant, mode: SpleefMode, teamCount: Int) {
    if (!sender.requireActiveSpleef()) return

    val result = GameService.withGameContext(SpleefGame.KEY) {
        SpleefService.startRound(variant, mode, teamCount)
    }

    when (result) {
        StartRoundResult.STARTED -> sender.sendText {
            appendSuccessPrefix()
            success("Die")
            appendSpace()
            variableValue(variant.displayName)
            appendSpace()
            if (mode == SpleefMode.TEAMS) {
                success("Team-Runde mit")
                appendSpace()
                variableValue(teamCount.toString())
                appendSpace()
                success("Teams wird vorbereitet...")
            } else {
                success("Runde wird vorbereitet...")
            }
        }

        StartRoundResult.ALREADY_RUNNING -> sender.sendText {
            appendErrorPrefix()
            error("Es läuft bereits eine Runde. Brich sie mit /$ROOT_COMMAND stop ab.")
        }

        StartRoundResult.CONFIG_INCOMPLETE -> sender.sendText {
            appendErrorPrefix()
            variableValue(variant.displayName)
            appendSpace()
            error("ist noch nicht fertig eingerichtet. Siehe /$ROOT_COMMAND status.")
        }

        StartRoundResult.NO_PLAYERS -> sender.sendText {
            appendErrorPrefix()
            error("Es sind keine Spieler im Event.")
        }

        StartRoundResult.NOT_ENOUGH_PLAYERS_FOR_TEAMS -> sender.sendText {
            appendErrorPrefix()
            error("Für eine Runde mit")
            appendSpace()
            variableValue(teamCount.toString())
            appendSpace()
            error("Teams braucht es mindestens")
            appendSpace()
            variableValue(teamCount.toString())
            appendSpace()
            error("Spieler.")
        }
    }
}
