package dev.slne.surf.survival.events.spleef.command.subcommand

import dev.jorel.commandapi.CommandAPICommand
import dev.jorel.commandapi.kotlindsl.anyExecutor
import dev.jorel.commandapi.kotlindsl.getValue
import dev.jorel.commandapi.kotlindsl.integerArgument
import dev.jorel.commandapi.kotlindsl.subcommand
import dev.slne.surf.api.core.messages.adventure.buildText
import dev.slne.surf.api.core.messages.adventure.sendText
import dev.slne.surf.api.core.messages.pagination.Pagination
import dev.slne.surf.survival.events.spleef.messaging.formatDuration
import dev.slne.surf.survival.events.spleef.messaging.spleefPlayerName
import dev.slne.surf.survival.events.spleef.service.OverallStanding
import dev.slne.surf.survival.events.spleef.service.RoundStanding
import dev.slne.surf.survival.events.spleef.service.SpleefMode
import dev.slne.surf.survival.events.spleef.service.SpleefService
import dev.slne.surf.survival.events.spleef.service.SpleefVariant
import org.bukkit.command.CommandSender

fun CommandAPICommand.standingsCommand() = subcommand("standings") {
    subcommand("round") {
        integerArgument("page", optional = true)

        anyExecutor { sender, args ->
            val page: Int? by args
            showLastRound(sender, page ?: 1)
        }
    }

    SpleefVariant.entries.forEach { variant ->
        subcommand(variant.commandName) {
            integerArgument("page", optional = true)

            anyExecutor { sender, args ->
                val page: Int? by args
                showOverallStandings(sender, variant, page ?: 1)
            }
        }
    }
}

private fun showOverallStandings(sender: CommandSender, variant: SpleefVariant, page: Int) {
    val standings = SpleefService.overallStandings(variant)

    if (standings.isEmpty()) {
        sender.sendText {
            appendInfoPrefix()
            info("Es wurde noch keine")
            appendSpace()
            variableValue(variant.displayName)
            appendSpace()
            info("Runde beendet.")
        }
        return
    }

    val pagination = Pagination<IndexedValue<OverallStanding>> {
        title {
            primary("Gesamtwertung ${variant.displayName}")
            spacer(" (${standings.size})")
        }

        rowRendererSimple { (index, standing) ->
            buildText {
                variableValue("#${index + 1}")
                appendSpace()
                variableValue(standing.name)
                appendSpace()
                spacer("(")
                variableValue(formatDuration(standing.totalSurvivalMillis))
                spacer(", ")
                variableValue(standing.wins.toString())
                spacer(if (standing.wins == 1) " Sieg, " else " Siege, ")
                variableValue(standing.roundsPlayed.toString())
                spacer(if (standing.roundsPlayed == 1) " Runde)" else " Runden)")
            }
        }
    }

    sender.sendText {
        append(pagination.renderComponent(standings.withIndex().toList(), page))
    }
}

private fun showLastRound(sender: CommandSender, page: Int) {
    val result = SpleefService.lastRoundResult()

    if (result == null) {
        sender.sendText {
            appendInfoPrefix()
            info("Es wurde noch keine Runde beendet.")
        }
        return
    }

    val pagination = Pagination<RoundStanding> {
        title {
            primary("Runde ${result.roundNumber}")
            spacer(" · ${result.variant.displayName}")
            if (result.mode == SpleefMode.TEAMS) spacer(" · ${result.mode.displayName}")
            spacer(" (${result.standings.size})")
        }

        rowRendererSimple { standing ->
            buildText {
                variableValue("#${standing.placement}")
                appendSpace()
                spleefPlayerName(standing.name, standing.team)
                appendSpace()
                spacer("(")
                variableValue(formatDuration(standing.survivalMillis))
                spacer(")")
            }
        }
    }

    sender.sendText {
        append(pagination.renderComponent(result.standings, page))
    }
}
