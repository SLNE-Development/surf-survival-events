package dev.slne.surf.survival.events.spleef.command.subcommand

import dev.jorel.commandapi.CommandAPICommand
import dev.jorel.commandapi.kotlindsl.anyExecutor
import dev.jorel.commandapi.kotlindsl.subcommand
import dev.slne.surf.api.core.messages.adventure.sendText
import dev.slne.surf.survival.events.base.service.GameService
import dev.slne.surf.survival.events.spleef.command.util.readableHeight
import dev.slne.surf.survival.events.spleef.config.SpleefConfig
import dev.slne.surf.survival.events.spleef.game.SpleefGame
import dev.slne.surf.survival.events.spleef.service.SpleefService
import dev.slne.surf.survival.events.spleef.service.SpleefState
import dev.slne.surf.survival.events.spleef.utils.PermissionList

fun CommandAPICommand.statusCommand() = subcommand("status") {
    withPermission(PermissionList.COMMAND_COMMUNITY_MANAGER)

    anyExecutor { sender, _ ->
        val active = GameService.isActiveGame(SpleefGame.KEY)
        val state = SpleefService.state()
        val round = SpleefService.roundNumber()

        sender.sendText {
            appendInfoPrefix()
            primary("Spleef Status")

            appendNewline()
            info("Session:")
            appendSpace()
            if (active) success("AKTIV") else error("INAKTIV")

            appendNewline()
            info("Runde:")
            appendSpace()
            when (state) {
                SpleefState.IDLE -> variableValue(if (round > 0) "Wartet auf Runde ${round + 1}" else "Noch keine Runde")
                SpleefState.PREPARING -> variableValue("Runde $round wird vorbereitet")
                SpleefState.COUNTDOWN -> variableValue("Runde $round im Countdown")
                SpleefState.RUNNING -> {
                    variableValue("Runde $round läuft")
                    appendSpace()
                    spacer("(")
                    variableValue("${SpleefService.aliveCount()}/${SpleefService.rosterSize()}")
                    spacer(" leben)")
                }

                SpleefState.FINISHED -> variableValue("Runde $round beendet")
            }

            val excludedNames = SpleefService.excludedPlayers().map(SpleefService::nameOf)
            appendNewline()
            info("Ausgeschlossen:")
            appendSpace()
            if (excludedNames.isEmpty()) {
                variableValue("niemand")
            } else {
                variableValue(excludedNames.joinToString(", "))
            }

            appendNewline()
            info("Konfiguration:")
            SpleefService.configChecks().forEach { check ->
                appendNewline()
                spacer("- ")
                variableValue(check.label)
                spacer(":")
                appendSpace()
                if (check.configured) success("OK") else error("NICHT GESETZT")
            }

            val gameplay = SpleefConfig.getConfig().gameplay
            appendNewline()
            spacer("- ")
            variableValue("Todeshöhe")
            spacer(":")
            appendSpace()
            if (gameplay.deathHeightEnabled) {
                variableValue("unter Y ${readableHeight(gameplay.deathHeight)}")
            } else {
                info("aus")
            }
        }
    }
}
